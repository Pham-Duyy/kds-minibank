package com.kds.minibank.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kds.minibank.dto.TransferResponse;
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
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.test.util.ReflectionTestUtils;

class TransferExecutorTest {

    /** 23:59:59.999999 ngay 23/12 gio Viet Nam. */
    private static final Instant NOW = Instant.parse("2026-12-23T16:59:59.999999Z");
    private static final IdempotentRequest REQUEST =
            IdempotentRequest.of(5L, "key", TransactionType.TRANSFER, 7L, "1000000008", 300L, "an trua");

    final AccountRepository accountRepository = mock(AccountRepository.class);
    final AccountEntryRepository entryRepository = mock(AccountEntryRepository.class);
    final AccountTransactionRepository transactionRepository = mock(AccountTransactionRepository.class);
    final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    final TransferExecutor executor = new TransferExecutor(accountRepository, entryRepository,
            transactionRepository, new IdempotencyService(transactionRepository),
            new LedgerWriter(transactionRepository, entryRepository, clock), clock);

    @BeforeEach
    void setUp() {
        when(transactionRepository.save(any())).thenAnswer(i -> {
            AccountTransaction saved = i.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 11L);
            return saved;
        });
        when(entryRepository.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    /** BR-15: ben gui chi mat dung so tien da chuyen, khong co phi. */
    @Test
    void br05_br06_br15_br17_writesOneTransactionAndTwoBalancedEntries() {
        Account source = account(7L, 1000L, AccountStatus.ACTIVE);
        Account destination = account(8L, 50L, AccountStatus.ACTIVE);

        TransferResponse response = executor.transfer(7L, 8L, 300L, "an trua", REQUEST);

        assertThat(response).isEqualTo(
                new TransferResponse(11L, TransactionType.TRANSFER, 7L, "1000000008", 300L, 700L, NOW));
        assertThat(source.getBalance()).isEqualTo(700L);
        assertThat(destination.getBalance()).isEqualTo(350L);

        ArgumentCaptor<AccountTransaction> transaction = ArgumentCaptor.forClass(AccountTransaction.class);
        verify(transactionRepository).save(transaction.capture());
        assertThat(transaction.getValue().getFromAccountId()).isEqualTo(7L);
        assertThat(transaction.getValue().getToAccountId()).isEqualTo(8L);
        assertThat(transaction.getValue().getCreatedBy()).isEqualTo(5L);

        ArgumentCaptor<AccountEntry> entries = ArgumentCaptor.forClass(AccountEntry.class);
        verify(entryRepository, times(2)).save(entries.capture());
        List<AccountEntry> saved = entries.getAllValues();
        assertThat(saved).extracting(AccountEntry::getTransactionId).containsOnly(11L);
        assertThat(saved).extracting(AccountEntry::getAccountId).containsExactly(7L, 8L);
        assertThat(saved).extracting(AccountEntry::getAmount).containsExactly(-300L, 300L);
        assertThat(saved).extracting(AccountEntry::getBalanceAfter).containsExactly(700L, 350L);
    }

    @ParameterizedTest
    @CsvSource({"7, 8", "8, 7"})
    void br16_locksInAscendingIdOrderInBothDirections(long from, long to) {
        account(7L, 1000L, AccountStatus.ACTIVE);
        account(8L, 1000L, AccountStatus.ACTIVE);

        assertThat(executor.transfer(from, to, 300L, null, REQUEST).fromAccountId()).isEqualTo(from);

        InOrder order = inOrder(accountRepository, transactionRepository);
        order.verify(accountRepository).findByIdForUpdate(7L);
        order.verify(accountRepository).findByIdForUpdate(8L);
        order.verify(transactionRepository).findByCreatedByAndIdempotencyKey(5L, "key");
        order.verify(transactionRepository).save(any());
    }

    /** Lan dau da rut can tai khoan: ket qua cu phai duoc tra truoc khi xet trang thai, so du. */
    @Test
    void br08_keyIsRecheckedAfterLockingAndBeforeOtherChecks() {
        account(7L, 0L, AccountStatus.LOCKED);
        Account destination = account(8L, 300L, AccountStatus.ACTIVE);
        when(accountRepository.findById(8L)).thenReturn(Optional.of(destination));
        AccountTransaction previous = new AccountTransaction(
                TransactionType.TRANSFER, 7L, 8L, 300L, "an trua", 5L, "key", REQUEST.hash(), NOW);
        ReflectionTestUtils.setField(previous, "id", 10L);
        when(transactionRepository.findByCreatedByAndIdempotencyKey(5L, "key")).thenReturn(Optional.of(previous));
        when(entryRepository.findByTransactionIdAndAccountId(10L, 7L))
                .thenReturn(Optional.of(new AccountEntry(10L, 7L, -300L, 0L, NOW)));

        assertThat(executor.transfer(7L, 8L, 300L, "an trua", REQUEST)).isEqualTo(
                new TransferResponse(10L, TransactionType.TRANSFER, 7L, "1000000008", 300L, 0L, NOW));
        verify(transactionRepository, never()).save(any());
    }

    @ParameterizedTest
    @CsvSource({"LOCKED, ACTIVE", "CLOSED, ACTIVE", "ACTIVE, LOCKED", "ACTIVE, CLOSED"})
    void br02_eitherAccountInactive_isRejectedBeforeBalanceCheck(AccountStatus source, AccountStatus destination) {
        account(7L, 0L, source);
        account(8L, 0L, destination);

        assertRejected(300L, ErrorCode.ACCOUNT_NOT_ACTIVE);
    }

    @Test
    void br03_oneDongShort_isRejectedBeforeLimitCheck() {
        account(7L, 299L, AccountStatus.ACTIVE);
        account(8L, 0L, AccountStatus.ACTIVE);
        when(transactionRepository.sumTransferred(anyLong(), any(), any())).thenReturn(50_000_000L);

        assertRejected(300L, ErrorCode.INSUFFICIENT_BALANCE);
    }

    @Test
    void br03_wholeBalance_canBeTransferred() {
        Account source = account(7L, 300L, AccountStatus.ACTIVE);
        account(8L, 0L, AccountStatus.ACTIVE);

        executor.transfer(7L, 8L, 300L, null, REQUEST);

        assertThat(source.getBalance()).isZero();
    }

    @Test
    void br07_exactlyTheLimit_isAcceptedAndOneMoreIsRejected() {
        account(7L, 100_000_000L, AccountStatus.ACTIVE);
        account(8L, 0L, AccountStatus.ACTIVE);
        when(transactionRepository.sumTransferred(anyLong(), any(), any())).thenReturn(49_999_700L);

        assertRejected(301L, ErrorCode.DAILY_LIMIT_EXCEEDED);
        assertThat(executor.transfer(7L, 8L, 300L, null, REQUEST).balanceAfter()).isEqualTo(99_999_700L);
    }

    @Test
    void br07_br18_limitCountsTheVietnameseBusinessDay() {
        account(7L, 1000L, AccountStatus.ACTIVE);
        account(8L, 0L, AccountStatus.ACTIVE);

        executor.transfer(7L, 8L, 300L, null, REQUEST);

        verify(transactionRepository).sumTransferred(
                7L, Instant.parse("2026-12-22T17:00:00Z"), Instant.parse("2026-12-23T17:00:00Z"));
    }

    private Account account(long id, long balance, AccountStatus status) {
        Account account = new Account(id, "100000000" + id, id, balance, status, NOW);
        when(accountRepository.findByIdForUpdate(id)).thenReturn(Optional.of(account));
        return account;
    }

    private void assertRejected(long amount, ErrorCode expected) {
        assertThatThrownBy(() -> executor.transfer(7L, 8L, amount, null, REQUEST))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getCode()).isEqualTo(expected));
        verify(transactionRepository, never()).save(any());
        verify(entryRepository, never()).save(any());
    }
}
