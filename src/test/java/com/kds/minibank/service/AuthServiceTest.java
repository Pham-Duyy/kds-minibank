package com.kds.minibank.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kds.minibank.dto.LoginRequest;
import com.kds.minibank.dto.LoginResponse;
import com.kds.minibank.entity.AppUser;
import com.kds.minibank.entity.Customer;
import com.kds.minibank.entity.UserRole;
import com.kds.minibank.entity.UserStatus;
import com.kds.minibank.exception.BusinessException;
import com.kds.minibank.exception.ErrorCode;
import com.kds.minibank.repository.AppUserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

class AuthServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-23T02:00:00Z");

    final AppUserRepository appUserRepository = mock(AppUserRepository.class);
    final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    final JwtService jwtService = mock(JwtService.class);
    AuthService service;

    @BeforeEach
    void setUp() {
        when(passwordEncoder.encode(any())).thenReturn("dummy-hash");
        when(passwordEncoder.matches("dung", "hash")).thenReturn(true);
        when(jwtService.issue(anyLong(), any(), anyBoolean())).thenReturn("token");
        service = new AuthService(appUserRepository, passwordEncoder, jwtService, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void br19_temporaryPasswordOneSecondBeforeExpiry_isAccepted() {
        customer(NOW.plusSeconds(1));

        assertThat(login("a@example.com", "dung")).isEqualTo(new LoginResponse("token", UserRole.CUSTOMER, true));
        verify(jwtService).issue(5L, UserRole.CUSTOMER, true);
    }

    @Test
    void br19_temporaryPasswordAtExpiry_isRejected() {
        customer(NOW);

        assertRejected("a@example.com", "dung", ErrorCode.TEMP_PASSWORD_EXPIRED);
    }

    @Test
    void br19_wrongPasswordOnExpiredAccount_doesNotRevealExpiry() {
        customer(NOW.minusSeconds(1));

        assertRejected("a@example.com", "sai", ErrorCode.INVALID_CREDENTIALS);
    }

    @Test
    void br19_initialStaffPassword_neverExpires() {
        user("admin", AppUser.forStaff("admin", "hash", UserRole.ADMIN));

        assertThat(login("admin", "dung")).isEqualTo(new LoginResponse("token", UserRole.ADMIN, true));
    }

    /** Uu tien hon loi het han; sai mat khau thi khong lo la tai khoan ton tai. */
    @Test
    void br20_disabledTeller_isRejectedOnlyWithTheRightPassword() {
        AppUser teller = AppUser.forTeller("lan", "Lan", "hash", NOW);
        teller.changeStatus(UserStatus.DISABLED);
        user("lan", teller);

        assertRejected("lan", "dung", ErrorCode.STAFF_DISABLED);
        assertRejected("lan", "sai", ErrorCode.INVALID_CREDENTIALS);
    }

    @Test
    void unknownUsernameAndWrongPassword_failIdentically() {
        customer(NOW.plusSeconds(1));

        String unknown = assertRejected("khong-co", "dung", ErrorCode.INVALID_CREDENTIALS);
        String wrong = assertRejected("a@example.com", "sai", ErrorCode.INVALID_CREDENTIALS);

        assertThat(unknown).isEqualTo(wrong);
        // Van so khop BCrypt mot lan khi username khong ton tai
        verify(passwordEncoder).matches("dung", "dummy-hash");
    }

    @Test
    void customerEmail_isCaseInsensitive() {
        customer(NOW.plusSeconds(1));

        assertThat(login("A@Example.COM", "dung").accessToken()).isEqualTo("token");
    }

    @Test
    void secretsAreNotPrinted() {
        assertThat(new LoginRequest("a", "bi-mat").toString()).doesNotContain("bi-mat");
        assertThat(new LoginResponse("token-that", UserRole.ADMIN, false).toString()).doesNotContain("token-that");
    }

    private LoginResponse login(String username, String password) {
        return service.login(new LoginRequest(username, password));
    }

    private String assertRejected(String username, String password, ErrorCode expected) {
        BusinessException[] thrown = new BusinessException[1];
        assertThatThrownBy(() -> login(username, password))
                .isInstanceOfSatisfying(BusinessException.class, e -> thrown[0] = e);
        assertThat(thrown[0].getCode()).isEqualTo(expected);
        verify(jwtService, never()).issue(eq(5L), any(), anyBoolean());
        return thrown[0].getMessage();
    }

    private void customer(Instant expiresAt) {
        user("a@example.com", AppUser.forCustomer(new Customer(3L, "A", LocalDate.of(2000, 1, 1),
                "001200000001", "a@example.com", "0900000001", NOW), "hash", expiresAt));
    }

    private void user(String username, AppUser user) {
        ReflectionTestUtils.setField(user, "id", 5L);
        when(appUserRepository.findByUsername(username)).thenReturn(Optional.of(user));
    }
}
