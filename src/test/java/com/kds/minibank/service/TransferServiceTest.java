package com.kds.minibank.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.kds.minibank.dto.TransferRequest;
import com.kds.minibank.dto.TransferResponse;
import com.kds.minibank.entity.Account;
import com.kds.minibank.entity.AccountStatus;
import com.kds.minibank.entity.AppUser;
import com.kds.minibank.entity.TransactionType;
import com.kds.minibank.exception.BusinessException;
import com.kds.minibank.exception.ErrorCode;
import com.kds.minibank.repository.AccountRepository;
import com.kds.minibank.repository.AppUserRepository;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.DataIntegrityViolationException;

class TransferServiceTest {

    private static final long USER = 5L;
    private static final long CUSTOMER = 3L;
    private static final Instant NOW = Instant.parse("2026-12-23T02:00:00Z");
    private static final TransferResponse RESPONSE =
            new TransferResponse(1L, TransactionType.TRANSFER, 7L, "1000000008", 100L, 900L, NOW);

    final AppUserRepository appUserRepository = mock(AppUserRepository.class);
    final AccountRepository accountRepository = mock(AccountRepository.class);
    final TransferExecutor executor = mock(TransferExecutor.class);
    final TransferService service =
            new TransferService(() -> USER, appUserRepository, accountRepository, executor);

    @BeforeEach
    void setUp() {
        user(CUSTOMER);
        Account source = account(7L, "1000000007", CUSTOMER);
        Account destination = account(8L, "1000000008", 4L);
        when(accountRepository.findById(7L)).thenReturn(Optional.of(source));
        when(accountRepository.findById(8L)).thenReturn(Optional.of(destination));
        when(accountRepository.findByAccountNumber("1000000007")).thenReturn(Optional.of(source));
        when(accountRepository.findByAccountNumber("1000000008")).thenReturn(Optional.of(destination));
    }

    @ParameterizedTest
    @ValueSource(longs = {1, 1_000_000_000})
    void br01_boundaryAmounts_areAccepted(long amount) {
        when(executor.transfer(eq(7L), eq(8L), eq(amount), any(), any())).thenReturn(RESPONSE);

        assertThat(service.transfer("key", request(7L, "1000000008", amount))).isEqualTo(RESPONSE);
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1, 1_000_000_001, Long.MIN_VALUE})
    void br01_amountsOutOfRange_areRejected(long amount) {
        assertRejected("key", request(7L, "1000000008", amount), ErrorCode.INVALID_AMOUNT);
        verifyNoInteractions(executor, accountRepository);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  "})
    void br08_missingKey_isRejected(String key) {
        assertRejected(key, request(7L, "1000000008", 100L), ErrorCode.IDEMPOTENCY_KEY_REQUIRED);
        verifyNoInteractions(executor, accountRepository);
    }

    @Test
    void br08_previousResult_isReturnedBeforeAnyOtherCheck() {
        when(executor.findPrevious(any())).thenReturn(Optional.of(RESPONSE));

        assertThat(service.transfer("key", request(7L, "1000000008", 100L))).isEqualTo(RESPONSE);
        verifyNoInteractions(accountRepository);
        verify(executor, never()).transfer(anyLong(), anyLong(), anyLong(), any(), any());
    }

    @Test
    void br08_uniqueViolation_returnsResultOfFirstRequest() {
        when(executor.transfer(anyLong(), anyLong(), anyLong(), any(), any()))
                .thenThrow(new DataIntegrityViolationException("uk"));
        when(executor.findPreviousInNewTransaction(any())).thenReturn(Optional.of(RESPONSE));

        assertThat(service.transfer("key", request(7L, "1000000008", 100L))).isEqualTo(RESPONSE);
    }

    @Test
    void sourceOfSomeoneElseOrUnknown_isDeniedWithSameMessage() {
        String notMine = assertRejected("key", request(8L, "1000000007", 100L), ErrorCode.ACCOUNT_ACCESS_DENIED);
        String unknown = assertRejected("key", request(99L, "1000000007", 100L), ErrorCode.ACCOUNT_ACCESS_DENIED);

        assertThat(unknown).isEqualTo(notMine);
        verify(executor, never()).transfer(anyLong(), anyLong(), anyLong(), any(), any());
    }

    @Test
    void staffWithoutCustomer_isDenied() {
        user(null);

        assertRejected("key", request(7L, "1000000008", 100L), ErrorCode.ACCOUNT_ACCESS_DENIED);
    }

    /** Khong phai chu tai khoan nguon thi khong duoc biet so tai khoan dich co ton tai hay khong. */
    @Test
    void ownershipIsCheckedBeforeDestination() {
        assertRejected("key", request(8L, "9999999999", 100L), ErrorCode.ACCOUNT_ACCESS_DENIED);
        verify(accountRepository, never()).findByAccountNumber(any());
    }

    @Test
    void unknownDestination_isRejected() {
        assertRejected("key", request(7L, "9999999999", 100L), ErrorCode.DESTINATION_ACCOUNT_NOT_FOUND);
    }

    @Test
    void br04_transferToSameAccount_isRejectedBeforeLocking() {
        assertRejected("key", request(7L, "1000000007", 100L), ErrorCode.SAME_ACCOUNT_TRANSFER);
        verify(executor, never()).transfer(anyLong(), anyLong(), anyLong(), any(), any());
    }

    private String assertRejected(String key, TransferRequest request, ErrorCode expected) {
        BusinessException[] thrown = new BusinessException[1];
        assertThatThrownBy(() -> service.transfer(key, request))
                .isInstanceOfSatisfying(BusinessException.class, e -> thrown[0] = e);
        assertThat(thrown[0].getCode()).isEqualTo(expected);
        return thrown[0].getMessage();
    }

    private void user(Long customerId) {
        AppUser user = mock(AppUser.class);
        when(user.getCustomerId()).thenReturn(customerId);
        when(appUserRepository.findById(USER)).thenReturn(Optional.of(user));
    }

    private static TransferRequest request(long from, String to, long amount) {
        return new TransferRequest(from, to, amount, null);
    }

    private static Account account(long id, String number, long customerId) {
        return new Account(id, number, customerId, 1000L, AccountStatus.ACTIVE, NOW);
    }
}
