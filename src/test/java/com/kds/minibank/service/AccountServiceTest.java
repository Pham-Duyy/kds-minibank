package com.kds.minibank.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.kds.minibank.dto.AccountResponse;
import com.kds.minibank.dto.PageResponse;
import com.kds.minibank.entity.Account;
import com.kds.minibank.entity.AccountStatus;
import com.kds.minibank.exception.AccountNotFoundException;
import com.kds.minibank.exception.BusinessException;
import com.kds.minibank.exception.ErrorCode;
import com.kds.minibank.repository.AccountRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    @Mock
    AccountRepository accountRepository;

    @Mock
    AccountAccessGuard accessGuard;

    @InjectMocks
    AccountService accountService;

    @Test
    void uc19_listMine_usesTheCustomerOfTheCaller() {
        Account account = new Account(1L, "1000000001", 7L, 500L, AccountStatus.LOCKED, Instant.EPOCH);
        when(accessGuard.restrictedToCustomer()).thenReturn(Optional.of(7L));
        when(accountRepository.findByCustomerId(7L, PageRequest.of(1, 5, Sort.by("id"))))
                .thenReturn(new PageImpl<>(List.of(account), PageRequest.of(1, 5), 6));

        PageResponse<AccountResponse> page = accountService.listMine(1, 5);

        assertThat(page.items()).containsExactly(AccountResponse.from(account));
        assertThat(page.totalItems()).isEqualTo(6);
    }

    /** Nhan vien da bi SecurityConfig chan; day la lop thu hai, khong bao gio tra tai khoan cua moi nguoi. */
    @Test
    void uc19_listMine_staff_isDenied() {
        when(accessGuard.restrictedToCustomer()).thenReturn(Optional.empty());

        assertThatThrownBy(() -> accountService.listMine(0, 20)).isInstanceOfSatisfying(BusinessException.class,
                e -> assertThat(e.getCode()).isEqualTo(ErrorCode.ACCOUNT_ACCESS_DENIED));
        verifyNoInteractions(accountRepository);
    }

    @Test
    void getAccount_found_returnsAllFields() {
        Instant created = Instant.parse("2026-12-18T02:00:00Z");
        when(accountRepository.findById(1L)).thenReturn(Optional.of(
                new Account(1L, "1000000001", 7L, 1_500_000L, AccountStatus.ACTIVE, created)));

        AccountResponse r = accountService.getAccount(1L);

        assertThat(r.id()).isEqualTo(1L);
        assertThat(r.accountNumber()).isEqualTo("1000000001");
        assertThat(r.customerId()).isEqualTo(7L);
        assertThat(r.balance()).isEqualTo(1_500_000L);
        assertThat(r.status()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(r.createdAt()).isEqualTo(created);
    }

    @Test
    void getAccount_notFound_throwsAccountNotFound() {
        when(accountRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> accountService.getAccount(999L))
                .isInstanceOf(AccountNotFoundException.class)
                .extracting(e -> ((AccountNotFoundException) e).getErrorCode())
                .isEqualTo("ACCOUNT_NOT_FOUND");
    }
}
