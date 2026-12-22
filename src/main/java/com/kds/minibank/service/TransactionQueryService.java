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
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * UC-09, UC-10. Chua co phan quyen: moi nguoi goi tam duoc coi la nhan vien.
 * Sprint 4 phai kiem tra quyen so huu va giau so du phia ben kia voi CUSTOMER.
 */
@Service
@Transactional(readOnly = true)
public class TransactionQueryService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final AccountRepository accountRepository;
    private final AccountEntryRepository entryRepository;
    private final AccountTransactionRepository transactionRepository;

    public TransactionQueryService(AccountRepository accountRepository, AccountEntryRepository entryRepository,
            AccountTransactionRepository transactionRepository) {
        this.accountRepository = accountRepository;
        this.entryRepository = entryRepository;
        this.transactionRepository = transactionRepository;
    }

    /** month = null: toan bo lich su. */
    public PageResponse<TransactionHistoryItemResponse> history(long accountId, YearMonth month, int page, int size) {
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
        AccountTransaction transaction = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new BusinessException(ErrorCode.TRANSACTION_NOT_FOUND,
                        "Giao dich khong ton tai: " + transactionId));
        Map<Long, AccountEntry> entries = entryRepository.findByTransactionId(transactionId).stream()
                .collect(Collectors.toMap(AccountEntry::getAccountId, Function.identity()));
        Map<Long, Account> accounts = accountRepository.findAllById(entries.keySet()).stream()
                .collect(Collectors.toMap(Account::getId, Function.identity()));
        return new TransactionDetailResponse(transaction.getId(), transaction.getType(), transaction.getAmount(),
                transaction.getDescription(),
                side(transaction.getFromAccountId(), accounts, entries),
                side(transaction.getToAccountId(), accounts, entries),
                transaction.getCreatedAt());
    }

    private static Side side(Long accountId, Map<Long, Account> accounts, Map<Long, AccountEntry> entries) {
        return accountId == null ? null
                : new Side(accounts.get(accountId).getAccountNumber(), entries.get(accountId).getBalanceAfter());
    }

    /** BR-18: thang bat dau luc 00:00 ngay 1 theo gio Viet Nam. */
    private static Instant startOf(YearMonth month) {
        return month.atDay(1).atStartOfDay(BUSINESS_ZONE).toInstant();
    }
}
