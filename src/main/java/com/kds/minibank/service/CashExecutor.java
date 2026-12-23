package com.kds.minibank.service;

import com.kds.minibank.dto.CashResponse;
import com.kds.minibank.entity.Account;
import com.kds.minibank.entity.AccountStatus;
import com.kds.minibank.entity.AccountTransaction;
import com.kds.minibank.entity.TransactionType;
import com.kds.minibank.exception.AccountNotFoundException;
import com.kds.minibank.exception.BusinessException;
import com.kds.minibank.exception.ErrorCode;
import com.kds.minibank.repository.AccountEntryRepository;
import com.kds.minibank.repository.AccountRepository;
import java.util.Optional;
import java.util.function.Function;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Cac buoc cua nap, rut tien can transaction. Tach khoi CashService de @Transactional co hieu luc. */
@Service
public class CashExecutor {

    private final AccountRepository accountRepository;
    private final AccountEntryRepository entryRepository;
    private final IdempotencyService idempotencyService;
    private final LedgerWriter ledgerWriter;

    public CashExecutor(AccountRepository accountRepository, AccountEntryRepository entryRepository,
            IdempotencyService idempotencyService, LedgerWriter ledgerWriter) {
        this.accountRepository = accountRepository;
        this.entryRepository = entryRepository;
        this.idempotencyService = idempotencyService;
        this.ledgerWriter = ledgerWriter;
    }

    @Transactional(readOnly = true)
    public Optional<CashResponse> findPrevious(IdempotentRequest request) {
        return idempotencyService.findPrevious(request).map(this::toResponse);
    }

    /** Sau loi UNIQUE, transaction cu da bi PostgreSQL huy nen phai doc trong transaction moi. */
    @Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW)
    public Optional<CashResponse> findPreviousInNewTransaction(IdempotentRequest request) {
        return idempotencyService.findPrevious(request).map(this::toResponse);
    }

    @Transactional
    public CashResponse deposit(long accountId, long amount, String description, IdempotentRequest request) {
        return executeLocked(accountId, request,
                account -> ledgerWriter.deposit(account, amount, description, request));
    }

    @Transactional
    public CashResponse withdraw(long accountId, long amount, String description, IdempotentRequest request) {
        return executeLocked(accountId, request, account -> {
            requireSufficientBalance(account, amount);
            return ledgerWriter.withdraw(account, amount, description, request);
        });
    }

    private CashResponse executeLocked(long accountId, IdempotentRequest request,
            Function<Account, LedgerWriter.Posting> action) {
        // BR-16: khoa truoc, moi kiem tra sau
        Account account = accountRepository.findByIdForUpdate(accountId)
                .orElseThrow(() -> new AccountNotFoundException(accountId));

        // Trong luc cho khoa, yeu cau trung key co the da xong. Phai xet truoc cac dieu kien ben duoi,
        // neu khong yeu cau gui lai se bao loi du lan dau da thanh cong.
        Optional<CashResponse> previous = idempotencyService.findPrevious(request).map(this::toResponse);
        if (previous.isPresent()) {
            return previous.get();
        }

        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw new BusinessException(ErrorCode.ACCOUNT_NOT_ACTIVE, "Tai khoan dang bi khoa hoac da dong");
        }

        LedgerWriter.Posting posting = action.apply(account);
        return CashResponse.of(posting.transaction(), posting.entry());
    }

    /** BR-03. Dung chung voi TransferExecutor. Khong ghi so du vao thong bao loi. */
    static void requireSufficientBalance(Account account, long amount) {
        if (account.getBalance() < amount) {
            throw new BusinessException(ErrorCode.INSUFFICIENT_BALANCE, "So du khong du");
        }
    }

    private CashResponse toResponse(AccountTransaction transaction) {
        long accountId = transaction.getType() == TransactionType.DEPOSIT
                ? transaction.getToAccountId() : transaction.getFromAccountId();
        return CashResponse.of(transaction,
                entryRepository.findByTransactionIdAndAccountId(transaction.getId(), accountId).orElseThrow());
    }
}
