package com.kds.minibank.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.kds.minibank.entity.AppUser;
import com.kds.minibank.entity.UserRole;
import com.kds.minibank.exception.BusinessException;
import com.kds.minibank.exception.ErrorCode;
import com.kds.minibank.repository.AccountRepository;
import com.kds.minibank.repository.AppUserRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class AccountAccessGuardTest {

    final AppUserRepository appUserRepository = mock(AppUserRepository.class);
    final AccountRepository accountRepository = mock(AccountRepository.class);
    final AccountAccessGuard guard = new AccountAccessGuard(() -> 5L, appUserRepository, accountRepository);

    @ParameterizedTest
    @EnumSource(value = UserRole.class, names = {"TELLER", "ADMIN"})
    void staff_canReadEveryAccount(UserRole role) {
        user(role, null);

        assertThat(guard.restrictedToCustomer()).isEmpty();
        assertThatCode(() -> guard.requireReadable(7L)).doesNotThrowAnyException();
        verifyNoInteractions(accountRepository);
    }

    @Test
    void customer_canReadOnlyOwnAccounts() {
        user(UserRole.CUSTOMER, 3L);
        when(accountRepository.existsByIdAndCustomerId(7L, 3L)).thenReturn(true);

        assertThat(guard.restrictedToCustomer()).contains(3L);
        assertThatCode(() -> guard.requireReadable(7L)).doesNotThrowAnyException();
        assertRejected(8L, ErrorCode.ACCOUNT_ACCESS_DENIED);
    }

    @Test
    void userNoLongerInDatabase_isUnauthenticated() {
        when(appUserRepository.findById(5L)).thenReturn(Optional.empty());

        assertRejected(7L, ErrorCode.UNAUTHENTICATED);
    }

    private void assertRejected(long accountId, ErrorCode expected) {
        assertThatThrownBy(() -> guard.requireReadable(accountId)).isInstanceOfSatisfying(BusinessException.class,
                e -> assertThat(e.getCode()).isEqualTo(expected));
    }

    private void user(UserRole role, Long customerId) {
        AppUser user = mock(AppUser.class);
        when(user.getRole()).thenReturn(role);
        when(user.getCustomerId()).thenReturn(customerId);
        when(appUserRepository.findById(5L)).thenReturn(Optional.of(user));
    }
}
