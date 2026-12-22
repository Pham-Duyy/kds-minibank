package com.kds.minibank.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kds.minibank.dto.CashResponse;
import com.kds.minibank.entity.Account;
import com.kds.minibank.entity.AccountEntry;
import com.kds.minibank.entity.AccountStatus;
import com.kds.minibank.entity.AccountTransaction;
import com.kds.minibank.entity.TransactionType;
import com.kds.minibank.exception.BusinessException;
import com.kds.minibank.exception.ErrorCode;
import com.kds.minibank.repository.AccountEntryRepository;
import com.kds.minibank.repository.AccountRepository;
import com.kds.minibank.repository.AccountTransactionRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

class CashExecutorTest {

    private static final Instant NOW = Instant.parse("2026-12-22T02:00:00Z");
    private static final IdempotentRequest REQUEST =
            IdempotentRequest.of(5L, "key", TransactionType.DEPOSIT, 7L, 300L, "nop");
    private static final IdempotentRequest WITHDRAW_REQUEST =
            IdempotentRequest.of(5L, "key", TransactionType.WITHDRAWAL, 7L, 1000L, "rut");

    final AccountRepository accountRepository = mock(AccountRepository.class);
    final AccountEntryRepository entryRepository = mock(AccountEntryRepository.class);
    final AccountTransactionRepository transactionRepository = mock(AccountTransactionRepository.class);

    final CashExecutor executor = new CashExecutor(accountRepository, entryRepository,
            new IdempotencyService(transactionRepository),
            new LedgerWriter(transactionRepository, entryRepository, Clock.fixed(NOW, ZoneOffset.UTC)));

    @Test
    void br06_br17_depositWritesTransactionAndMatchingEntry() {
        Account account = account(AccountStatus.ACTIVE);
        when(transactionRepository.save(any())).thenAnswer(i -> {
            AccountTransaction saved = i.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 11L);
            return saved;
        });
        when(entryRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        CashResponse response = executor.deposit(7L, 300L, "nop", REQUEST);

        assertThat(response).isEqualTo(new CashResponse(11L, 7L, TransactionType.DEPOSIT, 300L, 1300L, NOW));
        assertThat(account.getBalance()).isEqualTo(1300L);

        ArgumentCaptor<AccountTransaction> transaction = ArgumentCaptor.forClass(AccountTransaction.class);
        verify(transactionRepository).save(transaction.capture());
        assertThat(transaction.getValue().getFromAccountId()).isNull();
        assertThat(transaction.getValue().getToAccountId()).isEqualTo(7L);
        assertThat(transaction.getValue().getCreatedBy()).isEqualTo(5L);

        ArgumentCaptor<AccountEntry> entry = ArgumentCaptor.forClass(AccountEntry.class);
        verify(entryRepository).save(entry.capture());
        assertThat(entry.getValue().getTransactionId()).isEqualTo(11L);
        assertThat(entry.getValue().getAmount()).isEqualTo(300L);
        assertThat(entry.getValue().getBalanceAfter()).isEqualTo(1300L);
    }

    @ParameterizedTest
    @EnumSource(value = AccountStatus.class, names = {"LOCKED", "CLOSED"})
    void br02_accountNotActive_isRejected(AccountStatus status) {
        Account account = account(status);

        assertRejected(ErrorCode.ACCOUNT_NOT_ACTIVE);
        assertThat(account.getBalance()).isEqualTo(1000L);
    }

    @Test
    void unknownAccount_isRejected() {
        when(accountRepository.findByIdForUpdate(7L)).thenReturn(Optional.empty());

        assertRejected(ErrorCode.ACCOUNT_NOT_FOUND);
    }

    @Test
    void br03_br06_br17_withdrawWholeBalanceWritesTransactionAndNegativeEntry() {
        Account account = account(AccountStatus.ACTIVE);
        when(transactionRepository.save(any())).thenAnswer(i -> {
            AccountTransaction saved = i.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 12L);
            return saved;
        });
        when(entryRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        CashResponse response = executor.withdraw(7L, 1000L, "rut", WITHDRAW_REQUEST);

        assertThat(response).isEqualTo(new CashResponse(12L, 7L, TransactionType.WITHDRAWAL, 1000L, 0L, NOW));
        assertThat(account.getBalance()).isZero();

        ArgumentCaptor<AccountTransaction> transaction = ArgumentCaptor.forClass(AccountTransaction.class);
        verify(transactionRepository).save(transaction.capture());
        assertThat(transaction.getValue().getFromAccountId()).isEqualTo(7L);
        assertThat(transaction.getValue().getToAccountId()).isNull();
        assertThat(transaction.getValue().getAmount()).isEqualTo(1000L);

        ArgumentCaptor<AccountEntry> entry = ArgumentCaptor.forClass(AccountEntry.class);
        verify(entryRepository).save(entry.capture());
        assertThat(entry.getValue().getAmount()).isEqualTo(-1000L);
        assertThat(entry.getValue().getBalanceAfter()).isZero();
    }

    @Test
    void br03_withdrawOneDongMoreThanBalance_isRejectedWithoutRevealingBalance() {
        Account account = account(AccountStatus.ACTIVE);

        assertThatThrownBy(() -> executor.withdraw(7L, 1001L, "rut", WITHDRAW_REQUEST))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.INSUFFICIENT_BALANCE))
                .hasMessageNotContaining("1000");
        assertThat(account.getBalance()).isEqualTo(1000L);
        verify(transactionRepository, never()).save(any());
        verify(entryRepository, never()).save(any());
    }

    @ParameterizedTest
    @EnumSource(value = AccountStatus.class, names = {"LOCKED", "CLOSED"})
    void br02_withdrawFromInactiveAccount_isRejectedBeforeBalanceCheck(AccountStatus status) {
        account(status);

        assertThatThrownBy(() -> executor.withdraw(7L, 1001L, "rut", WITHDRAW_REQUEST))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.ACCOUNT_NOT_ACTIVE));
        verify(transactionRepository, never()).save(any());
    }

    private Account account(AccountStatus status) {
        Account account = new Account(7L, "1000000001", 1L, 1000L, status, NOW);
        when(accountRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(account));
        return account;
    }

    private void assertRejected(ErrorCode expected) {
        assertThatThrownBy(() -> executor.deposit(7L, 300L, "nop", REQUEST))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getCode()).isEqualTo(expected));
        verify(transactionRepository, never()).save(any());
        verify(entryRepository, never()).save(any());
    }
}
