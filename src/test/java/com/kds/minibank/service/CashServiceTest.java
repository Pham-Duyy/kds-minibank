package com.kds.minibank.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.kds.minibank.dto.CashRequest;
import com.kds.minibank.dto.CashResponse;
import com.kds.minibank.entity.TransactionType;
import com.kds.minibank.exception.BusinessException;
import com.kds.minibank.exception.ErrorCode;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

@ExtendWith(MockitoExtension.class)
class CashServiceTest {

    private static final CashResponse RESPONSE = new CashResponse(
            1L, 7L, TransactionType.DEPOSIT, 100L, 100L, Instant.parse("2026-12-22T02:00:00Z"));

    @Mock
    CashExecutor cashExecutor;

    CashService service;

    @BeforeEach
    void setUp() {
        service = new CashService(() -> 5L, cashExecutor);
    }

    @ParameterizedTest
    @ValueSource(longs = {1, 1_000_000_000})
    void br01_boundaryAmounts_areAccepted(long amount) {
        when(cashExecutor.deposit(eq(7L), eq(amount), any(), any())).thenReturn(RESPONSE);

        assertThat(service.deposit(7L, "key", new CashRequest(amount, null))).isEqualTo(RESPONSE);
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1, 1_000_000_001, Long.MIN_VALUE})
    void br01_amountsOutOfRange_areRejected(long amount) {
        assertRejected("key", amount, ErrorCode.INVALID_AMOUNT);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  "})
    void br08_missingKey_isRejected(String key) {
        assertRejected(key, 100L, ErrorCode.IDEMPOTENCY_KEY_REQUIRED);
    }

    @Test
    void br08_uniqueViolation_returnsResultOfFirstRequest() {
        when(cashExecutor.findPrevious(any())).thenReturn(Optional.empty());
        when(cashExecutor.deposit(anyLong(), anyLong(), any(), any()))
                .thenThrow(new DataIntegrityViolationException("uk"));
        when(cashExecutor.findPreviousInNewTransaction(any())).thenReturn(Optional.of(RESPONSE));

        assertThat(service.deposit(7L, "key", new CashRequest(100L, null))).isEqualTo(RESPONSE);
    }

    @Test
    void br08_hashDependsOnEveryPartOfTheRequest() {
        String base = hash(7L, 100L, "a");

        assertThat(hash(7L, 100L, "a")).isEqualTo(base).hasSize(64);
        assertThat(hash(8L, 100L, "a")).isNotEqualTo(base);
        assertThat(hash(7L, 101L, "a")).isNotEqualTo(base);
        assertThat(hash(7L, 100L, "b")).isNotEqualTo(base);
        assertThat(hash(7L, 100L, null)).isNotEqualTo(hash(7L, 100L, ""));
        assertThat(IdempotentRequest.of(5L, "key", TransactionType.WITHDRAWAL, 7L, 100L, "a").hash())
                .isNotEqualTo(base);
    }

    @ParameterizedTest
    @ValueSource(longs = {1, 1_000_000_000})
    void br01_withdrawBoundaryAmounts_areAccepted(long amount) {
        when(cashExecutor.withdraw(eq(7L), eq(amount), any(), any())).thenReturn(RESPONSE);

        assertThat(service.withdraw(7L, "key", new CashRequest(amount, null))).isEqualTo(RESPONSE);
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1, 1_000_000_001, Long.MIN_VALUE})
    void br01_withdrawAmountsOutOfRange_areRejected(long amount) {
        assertThatThrownBy(() -> service.withdraw(7L, "key", new CashRequest(amount, null)))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.INVALID_AMOUNT));
        verifyNoInteractions(cashExecutor);
    }

    @Test
    void br08_withdrawUniqueViolation_returnsResultOfFirstRequest() {
        when(cashExecutor.findPrevious(any())).thenReturn(Optional.empty());
        when(cashExecutor.withdraw(anyLong(), anyLong(), any(), any()))
                .thenThrow(new DataIntegrityViolationException("uk"));
        when(cashExecutor.findPreviousInNewTransaction(any())).thenReturn(Optional.of(RESPONSE));

        assertThat(service.withdraw(7L, "key", new CashRequest(100L, null))).isEqualTo(RESPONSE);
    }

    private static String hash(Object... content) {
        return IdempotentRequest.of(5L, "key", TransactionType.DEPOSIT, content).hash();
    }

    private void assertRejected(String key, long amount, ErrorCode expected) {
        assertThatThrownBy(() -> service.deposit(7L, key, new CashRequest(amount, null)))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getCode()).isEqualTo(expected));
        verifyNoInteractions(cashExecutor);
    }
}
