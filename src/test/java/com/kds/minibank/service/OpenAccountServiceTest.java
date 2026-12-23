package com.kds.minibank.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kds.minibank.dto.AccountResponse;
import com.kds.minibank.dto.OpenAccountRequest;
import com.kds.minibank.entity.Account;
import com.kds.minibank.entity.AccountStatus;
import com.kds.minibank.entity.Customer;
import com.kds.minibank.exception.BusinessException;
import com.kds.minibank.exception.ErrorCode;
import com.kds.minibank.repository.AccountRepository;
import com.kds.minibank.repository.CustomerRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OpenAccountServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-22T02:00:00Z");

    @Mock
    AccountRepository accountRepository;

    @Mock
    CustomerRepository customerRepository;

    @Mock
    AccountAccessGuard accessGuard;

    AccountService service;

    @BeforeEach
    void setUp() {
        service = new AccountService(
                accountRepository, customerRepository, accessGuard, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void br11_opensActiveAccountWithZeroBalance() {
        customerExists();
        when(accountRepository.countByCustomerIdAndStatusNot(7L, AccountStatus.CLOSED)).thenReturn(2L);
        when(accountRepository.nextAccountNumber()).thenReturn(1000000005L);
        when(accountRepository.save(any())).thenAnswer(i -> {
            Account a = i.getArgument(0);
            return new Account(9L, a.getAccountNumber(), a.getCustomerId(), a.getBalance(),
                    a.getStatus(), a.getCreatedAt());
        });

        AccountResponse response = service.openAccount(new OpenAccountRequest(7L));

        assertThat(response).isEqualTo(
                new AccountResponse(9L, "1000000005", 7L, 0L, AccountStatus.ACTIVE, NOW));
        InOrder order = inOrder(customerRepository, accountRepository);
        order.verify(customerRepository).findByIdForUpdate(7L);
        order.verify(accountRepository).countByCustomerIdAndStatusNot(7L, AccountStatus.CLOSED);
    }

    @Test
    void br12_threeOpenAccounts_isRejected() {
        customerExists();
        when(accountRepository.countByCustomerIdAndStatusNot(7L, AccountStatus.CLOSED)).thenReturn(3L);

        assertRejected(ErrorCode.ACCOUNT_LIMIT_REACHED);
    }

    @Test
    void customerNotFound_isRejected() {
        when(customerRepository.findByIdForUpdate(7L)).thenReturn(Optional.empty());

        assertRejected(ErrorCode.CUSTOMER_NOT_FOUND);
    }

    private void customerExists() {
        when(customerRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(new Customer(7L, "Nguyen Van A",
                LocalDate.of(2000, 1, 1), "001200000001", "a@example.com", "0900000001", NOW)));
    }

    private void assertRejected(ErrorCode expected) {
        assertThatThrownBy(() -> service.openAccount(new OpenAccountRequest(7L)))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getCode()).isEqualTo(expected));
        verify(accountRepository, never()).save(any());
    }
}
