package com.kds.minibank.service;

import com.kds.minibank.dto.TransferResponse;
import com.kds.minibank.entity.Account;
import com.kds.minibank.entity.AccountStatus;
import com.kds.minibank.entity.AccountTransaction;
import com.kds.minibank.exception.AccountNotFoundException;
import com.kds.minibank.exception.BusinessException;
import com.kds.minibank.exception.ErrorCode;
import com.kds.minibank.repository.AccountEntryRepository;
import com.kds.minibank.repository.AccountRepository;
import com.kds.minibank.repository.AccountTransactionRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Cac buoc cua chuyen tien can transaction. Tach khoi TransferService de @Transactional co hieu luc. */
@Service
public class TransferExecutor {

    static final long DAILY_LIMIT = 50_000_000L;
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final AccountRepository accountRepository;
    private final AccountEntryRepository entryRepository;
    private final AccountTransactionRepository transactionRepository;
    private final IdempotencyService idempotencyService;
    private final LedgerWriter ledgerWriter;
    private final Clock clock;

    public TransferExecutor(AccountRepository accountRepository, AccountEntryRepository entryRepository,
            AccountTransactionRepository transactionRepository, IdempotencyService idempotencyService,
            LedgerWriter ledgerWriter, Clock clock) {
        this.accountRepository = accountRepository;
        this.entryRepository = entryRepository;
        this.transactionRepository = transactionRepository;
        this.idempotencyService = idempotencyService;
        this.ledgerWriter = ledgerWriter;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Optional<TransferResponse> findPrevious(IdempotentRequest request) {
        return idempotencyService.findPrevious(request).map(this::toResponse);
    }

    /** Sau loi UNIQUE, transaction cu da bi PostgreSQL huy nen phai doc trong transaction moi. */
    @Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW)
    public Optional<TransferResponse> findPreviousInNewTransaction(IdempotentRequest request) {
        return idempotencyService.findPrevious(request).map(this::toResponse);
    }

    @Transactional
    public TransferResponse transfer(long sourceId, long destinationId, long amount, String description,
            IdempotentRequest request) {
        // BR-16: khoa truoc, moi kiem tra sau; luon khoa id nho truoc de A->B va B->A khong deadlock
        Account first = lock(Math.min(sourceId, destinationId));
        Account second = lock(Math.max(sourceId, destinationId));
        Account source = first.getId() == sourceId ? first : second;
        Account destination = source == first ? second : first;

        // Trong luc cho khoa, yeu cau trung key co the da xong. Phai xet truoc cac dieu kien ben duoi,
        // neu khong yeu cau gui lai se bao loi du lan dau da thanh cong.
        Optional<TransferResponse> previous = findPrevious(request);
        if (previous.isPresent()) {
            return previous.get();
        }

        requireBothActive(source, destination);
        CashExecutor.requireSufficientBalance(source, amount);
        // Mot moc thoi gian duy nhat cho han muc va created_at, de giao dich sat nua dem khong roi vao hai ngay
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        requireWithinDailyLimit(sourceId, amount, now);

        LedgerWriter.Posting posting =
                ledgerWriter.transfer(source, destination, amount, description, request, now);
        return TransferResponse.of(posting.transaction(), posting.entry(), destination.getAccountNumber());
    }

    private Account lock(long accountId) {
        return accountRepository.findByIdForUpdate(accountId)
                .orElseThrow(() -> new AccountNotFoundException(accountId));
    }

    /** BR-02. Khong noi ro ben nao, de nguoi gui khong biet trang thai tai khoan cua nguoi khac. */
    private static void requireBothActive(Account source, Account destination) {
        if (source.getStatus() != AccountStatus.ACTIVE || destination.getStatus() != AccountStatus.ACTIVE) {
            throw new BusinessException(ErrorCode.ACCOUNT_NOT_ACTIVE,
                    "Mot trong hai tai khoan dang bi khoa hoac da dong");
        }
    }

    /** BR-07, BR-18: ngay nghiep vu tu 00:00 den truoc 00:00 hom sau theo gio Viet Nam. */
    private void requireWithinDailyLimit(long sourceId, long amount, Instant now) {
        LocalDate today = LocalDate.ofInstant(now, BUSINESS_ZONE);
        long transferred = transactionRepository.sumTransferred(sourceId,
                today.atStartOfDay(BUSINESS_ZONE).toInstant(),
                today.plusDays(1).atStartOfDay(BUSINESS_ZONE).toInstant());
        if (transferred + amount > DAILY_LIMIT) {
            throw new BusinessException(ErrorCode.DAILY_LIMIT_EXCEEDED,
                    "Vuot han muc chuyen " + DAILY_LIMIT + " VND mot ngay");
        }
    }

    private TransferResponse toResponse(AccountTransaction transaction) {
        return TransferResponse.of(transaction,
                entryRepository.findByTransactionIdAndAccountId(
                        transaction.getId(), transaction.getFromAccountId()).orElseThrow(),
                accountRepository.findById(transaction.getToAccountId()).orElseThrow().getAccountNumber());
    }
}
