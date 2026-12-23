package com.kds.minibank.service;

import com.kds.minibank.entity.Account;
import com.kds.minibank.entity.AccountEntry;
import com.kds.minibank.entity.AccountTransaction;
import com.kds.minibank.entity.TransactionType;
import com.kds.minibank.repository.AccountEntryRepository;
import com.kds.minibank.repository.AccountTransactionRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Noi DUY NHAT duoc doi so du: moi lan doi luon ghi kem giao dich va but toan (BR-06, BR-17).
 * Tai khoan truyen vao phai da duoc khoa (BR-16), nen bat buoc goi ben trong transaction co san.
 */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class LedgerWriter {

    private final AccountTransactionRepository transactionRepository;
    private final AccountEntryRepository entryRepository;
    private final Clock clock;

    public LedgerWriter(AccountTransactionRepository transactionRepository,
            AccountEntryRepository entryRepository, Clock clock) {
        this.transactionRepository = transactionRepository;
        this.entryRepository = entryRepository;
        this.clock = clock;
    }

    /** Tra ve giao dich va but toan cua tai khoan duoc nap. */
    public Posting deposit(Account account, long amount, String description, IdempotentRequest request) {
        AccountTransaction transaction = record(
                TransactionType.DEPOSIT, null, account.getId(), amount, description, request);
        return new Posting(transaction, post(transaction, account, amount));
    }

    /** Tra ve giao dich va but toan am cua tai khoan bi rut. */
    public Posting withdraw(Account account, long amount, String description, IdempotentRequest request) {
        AccountTransaction transaction = record(
                TransactionType.WITHDRAWAL, account.getId(), null, amount, description, request);
        return new Posting(transaction, post(transaction, account, -amount));
    }

    /** Tra ve giao dich va but toan cua tai khoan NGUON. now: moc thoi gian da dung de tinh han muc ngay. */
    public Posting transfer(Account source, Account destination, long amount, String description,
            IdempotentRequest request, Instant now) {
        AccountTransaction transaction = record(TransactionType.TRANSFER, source.getId(), destination.getId(),
                amount, description, request, now);
        AccountEntry sourceEntry = post(transaction, source, -amount);
        post(transaction, destination, amount);
        return new Posting(transaction, sourceEntry);
    }

    private AccountTransaction record(TransactionType type, Long fromAccountId, Long toAccountId, long amount,
            String description, IdempotentRequest request) {
        return record(type, fromAccountId, toAccountId, amount, description, request,
                clock.instant().truncatedTo(ChronoUnit.MICROS));
    }

    private AccountTransaction record(TransactionType type, Long fromAccountId, Long toAccountId, long amount,
            String description, IdempotentRequest request, Instant now) {
        return transactionRepository.save(new AccountTransaction(type, fromAccountId, toAccountId, amount,
                description, request.userId(), request.key(), request.hash(), now));
    }

    private AccountEntry post(AccountTransaction transaction, Account account, long delta) {
        long balanceAfter = account.changeBalance(delta);
        return entryRepository.save(new AccountEntry(
                transaction.getId(), account.getId(), delta, balanceAfter, transaction.getCreatedAt()));
    }

    public record Posting(AccountTransaction transaction, AccountEntry entry) {
    }
}
