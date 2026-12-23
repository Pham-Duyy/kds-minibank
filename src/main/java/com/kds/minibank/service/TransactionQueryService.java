package com.kds.minibank.service;

import com.kds.minibank.dto.PageResponse;
import com.kds.minibank.dto.TransactionDetailResponse;
import com.kds.minibank.dto.TransactionDetailResponse.Side;
import com.kds.minibank.dto.TransactionHistoryItemResponse;
import com.kds.minibank.entity.Account;
import com.kds.minibank.entity.AccountEntry;
import com.kds.minibank.entity.AccountTransaction;
import com.kds.minibank.exception.AccountNotFoundException;
import com.kds.minibank.exception.BusinessException;
import com.kds.minibank.exception.ErrorCode;
import com.kds.minibank.repository.AccountEntryRepository;
import com.kds.minibank.repository.AccountRepository;
import com.kds.minibank.repository.AccountTransactionRepository;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** UC-09, UC-10. Khach chi xem duoc cua minh va khong bao gio thay so du cua nguoi khac. */
@Service
@Transactional(readOnly = true)
public class TransactionQueryService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final AccountRepository accountRepository;
    private final AccountEntryRepository entryRepository;
    private final AccountTransactionRepository transactionRepository;
    private final AccountAccessGuard accessGuard;

    public TransactionQueryService(AccountRepository accountRepository, AccountEntryRepository entryRepository,
            AccountTransactionRepository transactionRepository, AccountAccessGuard accessGuard) {
        this.accountRepository = accountRepository;
        this.entryRepository = entryRepository;
        this.transactionRepository = transactionRepository;
        this.accessGuard = accessGuard;
    }

    /** month = null: toan bo lich su. */
    public PageResponse<TransactionHistoryItemResponse> history(long accountId, YearMonth month, int page, int size) {
        accessGuard.requireReadable(accountId);
        if (!accountRepository.existsById(accountId)) {
            throw new AccountNotFoundException(accountId);
        }
        Pageable pageable = PageRequest.of(page, size);
        Page<TransactionHistoryItemResponse> items = month == null
                ? entryRepository.findHistory(accountId, pageable)
                : entryRepository.findHistoryBetween(
                        accountId, startOf(month), startOf(month.plusMonths(1)), pageable);
        return PageResponse.from(items, Function.identity());
    }

    public TransactionDetailResponse detail(long transactionId) {
        Optional<Long> viewer = accessGuard.restrictedToCustomer();
        AccountTransaction transaction = transactionRepository.findById(transactionId)
                .orElseThrow(() -> viewer.isPresent() ? AccountAccessGuard.denied()
                        : new BusinessException(ErrorCode.TRANSACTION_NOT_FOUND,
                                "Giao dich khong ton tai: " + transactionId));
        Map<Long, AccountEntry> entries = entryRepository.findByTransactionId(transactionId).stream()
                .collect(Collectors.toMap(AccountEntry::getAccountId, Function.identity()));
        Map<Long, Account> accounts = accountRepository.findAllById(entries.keySet()).stream()
                .collect(Collectors.toMap(Account::getId, Function.identity()));
        if (viewer.isPresent() && accounts.values().stream().noneMatch(account -> isVisibleTo(viewer, account))) {
            throw AccountAccessGuard.denied();
        }
        return new TransactionDetailResponse(transaction.getId(), transaction.getType(), transaction.getAmount(),
                transaction.getDescription(),
                side(transaction.getFromAccountId(), accounts, entries, viewer),
                side(transaction.getToAccountId(), accounts, entries, viewer),
                transaction.getCreatedAt());
    }

    private static Side side(Long accountId, Map<Long, Account> accounts, Map<Long, AccountEntry> entries,
            Optional<Long> viewer) {
        if (accountId == null) {
            return null;
        }
        Account account = accounts.get(accountId);
        return new Side(account.getAccountNumber(),
                isVisibleTo(viewer, account) ? entries.get(accountId).getBalanceAfter() : null);
    }

    /** viewer rong: nhan vien, thay moi tai khoan. */
    private static boolean isVisibleTo(Optional<Long> viewer, Account account) {
        return viewer.isEmpty() || viewer.get() == account.getCustomerId();
    }

    /** BR-18: thang bat dau luc 00:00 ngay 1 theo gio Viet Nam. */
    private static Instant startOf(YearMonth month) {
        return month.atDay(1).atStartOfDay(BUSINESS_ZONE).toInstant();
    }
}
