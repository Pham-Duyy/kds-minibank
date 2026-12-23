package com.kds.minibank.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.kds.minibank.dto.TransactionDetailResponse;
import com.kds.minibank.dto.TransactionDetailResponse.Side;
import com.kds.minibank.entity.Account;
import com.kds.minibank.entity.AccountEntry;
import com.kds.minibank.entity.AccountStatus;
import com.kds.minibank.entity.AccountTransaction;
import com.kds.minibank.entity.TransactionType;
import com.kds.minibank.exception.AccountNotFoundException;
import com.kds.minibank.exception.BusinessException;
import com.kds.minibank.exception.ErrorCode;
import com.kds.minibank.repository.AccountEntryRepository;
import com.kds.minibank.repository.AccountRepository;
import com.kds.minibank.repository.AccountTransactionRepository;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class TransactionQueryServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-22T02:00:00Z");

    @Mock
    AccountRepository accountRepository;

    @Mock
    AccountEntryRepository entryRepository;

    @Mock
    AccountTransactionRepository transactionRepository;

    @Mock
    AccountAccessGuard accessGuard;

    @InjectMocks
    TransactionQueryService service;

    @ParameterizedTest
    @CsvSource({
            "2026-12, 2026-11-30T17:00:00Z, 2026-12-31T17:00:00Z",
            "2027-01, 2026-12-31T17:00:00Z, 2027-01-31T17:00:00Z",
            "2028-02, 2028-01-31T17:00:00Z, 2028-02-29T17:00:00Z"
    })
    void br18_monthIsConvertedUsingVietnamTime(YearMonth month, Instant start, Instant end) {
        when(accountRepository.existsById(7L)).thenReturn(true);
        when(entryRepository.findHistoryBetween(7L, start, end, PageRequest.of(1, 5))).thenReturn(Page.empty());

        service.history(7L, month, 1, 5);

        verify(entryRepository).findHistoryBetween(7L, start, end, PageRequest.of(1, 5));
    }

    @Test
    void history_unknownAccount_isRejected() {
        assertThatThrownBy(() -> service.history(7L, null, 0, 20)).isInstanceOf(AccountNotFoundException.class);
        verifyNoInteractions(entryRepository);
    }

    @Test
    void detail_deposit_hasOnlyTo() {
        givenTransaction(TransactionType.DEPOSIT, null, 1L);
        when(entryRepository.findByTransactionId(9L)).thenReturn(List.of(entry(1L, 100, 600)));
        when(accountRepository.findAllById(Set.of(1L))).thenReturn(List.of(account(1L)));

        assertThat(service.detail(9L)).isEqualTo(new TransactionDetailResponse(
                9L, TransactionType.DEPOSIT, 100, "nd", null, new Side("1000000001", 600), NOW));
    }

    @Test
    void detail_withdrawal_hasOnlyFromAndPositiveAmount() {
        givenTransaction(TransactionType.WITHDRAWAL, 1L, null);
        when(entryRepository.findByTransactionId(9L)).thenReturn(List.of(entry(1L, -100, 400)));
        when(accountRepository.findAllById(Set.of(1L))).thenReturn(List.of(account(1L)));

        assertThat(service.detail(9L)).isEqualTo(new TransactionDetailResponse(
                9L, TransactionType.WITHDRAWAL, 100, "nd", new Side("1000000001", 400), null, NOW));
    }

    @Test
    void detail_transfer_hasBothSides() {
        givenTransaction(TransactionType.TRANSFER, 2L, 1L);
        when(entryRepository.findByTransactionId(9L)).thenReturn(List.of(entry(1L, 100, 600), entry(2L, -100, 0)));
        when(accountRepository.findAllById(any())).thenReturn(List.of(account(1L), account(2L)));

        assertThat(service.detail(9L)).isEqualTo(new TransactionDetailResponse(9L, TransactionType.TRANSFER, 100,
                "nd", new Side("1000000002", 0), new Side("1000000001", 600), NOW));
    }

    @Test
    void detail_unknownTransaction_isRejected() {
        assertThatThrownBy(() -> service.detail(9L)).isInstanceOfSatisfying(BusinessException.class,
                e -> assertThat(e.getCode()).isEqualTo(ErrorCode.TRANSACTION_NOT_FOUND));
    }

    private void givenTransaction(TransactionType type, Long from, Long to) {
        AccountTransaction transaction = new AccountTransaction(type, from, to, 100, "nd", 5L, "key", "hash", NOW);
        ReflectionTestUtils.setField(transaction, "id", 9L);
        when(transactionRepository.findById(9L)).thenReturn(Optional.of(transaction));
    }

    private static AccountEntry entry(long accountId, long amount, long balanceAfter) {
        return new AccountEntry(9L, accountId, amount, balanceAfter, NOW);
    }

    private static Account account(long id) {
        return new Account(id, "100000000" + id, 1L, 0, AccountStatus.ACTIVE, NOW);
    }
}
