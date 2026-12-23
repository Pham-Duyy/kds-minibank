package com.kds.minibank.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kds.minibank.dto.AccountResponse;
import com.kds.minibank.dto.ChangeAccountStatusRequest;
import com.kds.minibank.entity.Account;
import com.kds.minibank.entity.AccountStatus;
import com.kds.minibank.entity.AccountStatusLog;
import com.kds.minibank.exception.BusinessException;
import com.kds.minibank.exception.ErrorCode;
import com.kds.minibank.repository.AccountRepository;
import com.kds.minibank.repository.AccountStatusLogRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;

class AccountStatusServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-23T02:00:00Z");

    final AccountRepository accountRepository = mock(AccountRepository.class);
    final AccountStatusLogRepository statusLogRepository = mock(AccountStatusLogRepository.class);
    final AccountStatusService service = new AccountStatusService(
            accountRepository, statusLogRepository, () -> 9L, Clock.fixed(NOW, ZoneOffset.UTC));

    /** BR-13 va cac cap duoc phep o SRS muc 5.6. */
    @ParameterizedTest
    @CsvSource({"ACTIVE,LOCKED", "LOCKED,ACTIVE", "ACTIVE,CLOSED", "LOCKED,CLOSED"})
    void br13_validTransition_changesStatusAndWritesLog(AccountStatus from, AccountStatus to) {
        Account account = account(from, 0);

        assertThat(change(to).status()).isEqualTo(to);

        assertThat(account.getStatus()).isEqualTo(to);
        ArgumentCaptor<AccountStatusLog> log = ArgumentCaptor.forClass(AccountStatusLog.class);
        verify(statusLogRepository).save(log.capture());
        assertThat(log.getValue().getAccountId()).isEqualTo(1L);
        assertThat(log.getValue().getOldStatus()).isEqualTo(from);
        assertThat(log.getValue().getNewStatus()).isEqualTo(to);
        assertThat(log.getValue().getReason()).isEqualTo("mat giay to");
        assertThat(log.getValue().getChangedBy()).isEqualTo(9L);
        assertThat(log.getValue().getChangedAt()).isEqualTo(NOW);
    }

    @ParameterizedTest
    @CsvSource({"ACTIVE,ACTIVE", "LOCKED,LOCKED", "CLOSED,ACTIVE", "CLOSED,LOCKED", "CLOSED,CLOSED"})
    void invalidTransition_isRejected(AccountStatus from, AccountStatus to) {
        assertRejected(account(from, 0), to, ErrorCode.INVALID_STATUS_TRANSITION);
    }

    @ParameterizedTest
    @EnumSource(value = AccountStatus.class, names = {"ACTIVE", "LOCKED"})
    void br14_accountWithOneDong_cannotBeClosed(AccountStatus from) {
        assertRejected(account(from, 1), AccountStatus.CLOSED, ErrorCode.ACCOUNT_BALANCE_NOT_ZERO);
    }

    @Test
    void accountWithMoney_canBeLocked() {
        account(AccountStatus.ACTIVE, 500);

        assertThat(change(AccountStatus.LOCKED).balance()).isEqualTo(500);
    }

    @Test
    void unknownAccount_isNotFound() {
        assertThatThrownBy(() -> change(AccountStatus.LOCKED)).isInstanceOfSatisfying(BusinessException.class,
                e -> assertThat(e.getCode()).isEqualTo(ErrorCode.ACCOUNT_NOT_FOUND));
    }

    private void assertRejected(Account account, AccountStatus to, ErrorCode expected) {
        AccountStatus before = account.getStatus();
        assertThatThrownBy(() -> change(to)).isInstanceOfSatisfying(BusinessException.class,
                e -> assertThat(e.getCode()).isEqualTo(expected));
        assertThat(account.getStatus()).isEqualTo(before);
        verify(statusLogRepository, never()).save(any());
    }

    private AccountResponse change(AccountStatus to) {
        return service.change(1L, new ChangeAccountStatusRequest(to.name(), "  mat giay to "));
    }

    private Account account(AccountStatus status, long balance) {
        Account account = new Account(1L, "1000000001", 3L, balance, status, NOW);
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(account));
        return account;
    }
}
