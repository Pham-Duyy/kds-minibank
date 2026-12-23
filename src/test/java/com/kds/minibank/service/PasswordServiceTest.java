package com.kds.minibank.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kds.minibank.dto.ChangePasswordRequest;
import com.kds.minibank.dto.ChangePasswordResponse;
import com.kds.minibank.dto.ResetPasswordResponse;
import com.kds.minibank.entity.AppUser;
import com.kds.minibank.entity.Customer;
import com.kds.minibank.entity.UserRole;
import com.kds.minibank.exception.BusinessException;
import com.kds.minibank.exception.ErrorCode;
import com.kds.minibank.repository.AppUserRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

class PasswordServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-23T02:00:00Z");
    private static final String CURRENT = "matkhau-cu-1";

    final AppUserRepository appUserRepository = mock(AppUserRepository.class);
    final JwtService jwtService = mock(JwtService.class);
    /** BCrypt that (muc nhe nhat), vi gioi han 72 byte la cua chinh BCrypt. */
    final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
    final PasswordService service = new PasswordService(appUserRepository, passwordEncoder,
            new TemporaryPasswordGenerator(), jwtService, () -> 5L, Clock.fixed(NOW, ZoneOffset.UTC));

    AppUser user;

    @BeforeEach
    void setUp() {
        customer(NOW.plusSeconds(1));
        when(jwtService.issue(5L, UserRole.CUSTOMER, false)).thenReturn("token-moi");
    }

    /** BR-19: con 1 giay thi van doi duoc. */
    @Test
    void br19_change_replacesPasswordClearsFlagAndReturnsNewToken() {
        assertThat(change(CURRENT, "matkhau-moi-2")).isEqualTo(new ChangePasswordResponse("token-moi"));

        assertThat(passwordEncoder.matches("matkhau-moi-2", user.getPasswordHash())).isTrue();
        assertThat(user.isMustChangePassword()).isFalse();
        assertThat(user.getTempPasswordExpiresAt()).isNull();
    }

    @Test
    void br19_change_atExpiryOfTemporaryPassword_isRejected() {
        customer(NOW);

        assertRejected(CURRENT, "matkhau-moi-2", ErrorCode.TEMP_PASSWORD_EXPIRED);
    }

    @Test
    void br19_initialStaffPassword_canBeChangedAnyTime() {
        user(AppUser.forStaff("admin", passwordEncoder.encode(CURRENT), UserRole.ADMIN));
        when(jwtService.issue(5L, UserRole.ADMIN, false)).thenReturn("token-admin");

        assertThat(change(CURRENT, "matkhau-moi-2").accessToken()).isEqualTo("token-admin");
    }

    static Stream<String> weakPasswords() {
        return Stream.of("", "abcdef1", "abcdefgh", "12345678", "1234 !@#", CURRENT,
                "a1" + "x".repeat(71), "a1" + "ệ".repeat(24));
    }

    @ParameterizedTest
    @MethodSource("weakPasswords")
    void weakNewPassword_isRejected(String password) {
        assertRejected(CURRENT, password, ErrorCode.WEAK_PASSWORD);
    }

    static Stream<String> strongPasswords() {
        return Stream.of("abcdefg1", "1234567a", " mật khẩu 1 ", "ấấấấấấấ1", "a1!@#$%^",
                "a1" + "x".repeat(70));
    }

    @ParameterizedTest
    @MethodSource("strongPasswords")
    void strongNewPassword_isStoredExactlyAsTyped(String password) {
        change(CURRENT, password);

        assertThat(passwordEncoder.matches(password, user.getPasswordHash())).isTrue();
        assertThat(passwordEncoder.matches(password + "x", user.getPasswordHash()))
                .isEqualTo(password.length() == 72); // BCrypt bo qua phan sau byte 72
    }

    @Test
    void wrongCurrentPassword_isReportedBeforeOtherErrors() {
        customer(NOW);

        assertRejected("sai", "yeu", ErrorCode.WRONG_CURRENT_PASSWORD);
    }

    @Test
    void expiredTemporaryPassword_isReportedBeforeWeakPassword() {
        customer(NOW);

        assertRejected(CURRENT, "yeu", ErrorCode.TEMP_PASSWORD_EXPIRED);
    }

    @Test
    void br19_reset_issuesNewTemporaryPasswordFor24Hours() {
        user.changePassword(passwordEncoder.encode(CURRENT));

        ResetPasswordResponse response = service.reset(3L);

        assertThat(response.username()).isEqualTo("a@example.com");
        assertThat(response.temporaryPasswordExpiresAt()).isEqualTo(NOW.plus(Duration.ofHours(24)));
        assertThat(passwordEncoder.matches(response.temporaryPassword(), user.getPasswordHash())).isTrue();
        assertThat(passwordEncoder.matches(CURRENT, user.getPasswordHash())).isFalse();
        assertThat(user.isMustChangePassword()).isTrue();
        assertThat(user.getTempPasswordExpiresAt()).isEqualTo(response.temporaryPasswordExpiresAt());
    }

    @Test
    void reset_unknownCustomer_isNotFound() {
        assertThatThrownBy(() -> service.reset(99L)).isInstanceOfSatisfying(BusinessException.class,
                e -> assertThat(e.getCode()).isEqualTo(ErrorCode.CUSTOMER_NOT_FOUND));
    }

    @Test
    void resetStaff_onlyForTellers() {
        AppUser teller = AppUser.forTeller("lan", "Lan", passwordEncoder.encode(CURRENT), NOW);
        AppUser admin = AppUser.forStaff("admin", "bam", UserRole.ADMIN);
        when(appUserRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(teller));
        when(appUserRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(admin));

        ResetPasswordResponse response = service.resetStaff(7L);

        assertThat(response.temporaryPasswordExpiresAt()).isEqualTo(NOW.plus(Duration.ofHours(24)));
        assertThat(passwordEncoder.matches(response.temporaryPassword(), teller.getPasswordHash())).isTrue();
        assertThat(teller.isMustChangePassword()).isTrue();
        for (long id : new long[] {1L, 99L}) {
            assertThatThrownBy(() -> service.resetStaff(id)).isInstanceOfSatisfying(BusinessException.class,
                    e -> assertThat(e.getCode()).isEqualTo(ErrorCode.STAFF_NOT_FOUND));
        }
        assertThat(admin.getPasswordHash()).isEqualTo("bam");
    }

    @Test
    void br19_resetAdmin_issuesTemporaryPasswordFor24Hours() {
        AppUser admin = AppUser.forStaff("admin", passwordEncoder.encode(CURRENT), UserRole.ADMIN);
        admin.changePassword(passwordEncoder.encode(CURRENT));
        when(appUserRepository.findByRoleForUpdate(UserRole.ADMIN)).thenReturn(List.of(admin));

        ResetPasswordResponse response = service.resetAdmin();

        assertThat(response.username()).isEqualTo("admin");
        assertThat(response.temporaryPasswordExpiresAt()).isEqualTo(NOW.plus(Duration.ofHours(24)));
        assertThat(passwordEncoder.matches(response.temporaryPassword(), admin.getPasswordHash())).isTrue();
        assertThat(passwordEncoder.matches(CURRENT, admin.getPasswordHash())).isFalse();
        assertThat(admin.isMustChangePassword()).isTrue();
        assertThat(admin.getTempPasswordExpiresAt()).isEqualTo(NOW.plus(Duration.ofHours(24)));
    }

    @Test
    void resetAdmin_withoutExactlyOneAdmin_changesNothing() {
        AppUser first = AppUser.forStaff("admin-1", "bam-1", UserRole.ADMIN);
        AppUser second = AppUser.forStaff("admin-2", "bam-2", UserRole.ADMIN);
        when(appUserRepository.findByRoleForUpdate(UserRole.ADMIN))
                .thenReturn(List.of()).thenReturn(List.of(first, second));

        assertThatThrownBy(service::resetAdmin).isInstanceOf(IllegalStateException.class).hasMessageContaining("0");
        assertThatThrownBy(service::resetAdmin).isInstanceOf(IllegalStateException.class).hasMessageContaining("2");

        assertThat(first.getPasswordHash()).isEqualTo("bam-1");
        assertThat(second.getPasswordHash()).isEqualTo("bam-2");
    }

    @Test
    void secretsAreNotPrinted() {
        assertThat(new ChangePasswordRequest("bi-mat-1", "bi-mat-2").toString()).doesNotContain("bi-mat");
        assertThat(new ChangePasswordResponse("bi-mat").toString()).doesNotContain("bi-mat");
        assertThat(new ResetPasswordResponse("a", "bi-mat", NOW).toString()).doesNotContain("bi-mat");
    }

    private ChangePasswordResponse change(String current, String next) {
        return service.change(new ChangePasswordRequest(current, next));
    }

    private void assertRejected(String current, String next, ErrorCode expected) {
        String hash = user.getPasswordHash();
        assertThatThrownBy(() -> change(current, next)).isInstanceOfSatisfying(BusinessException.class,
                e -> assertThat(e.getCode()).isEqualTo(expected));
        assertThat(user.getPasswordHash()).isEqualTo(hash);
        assertThat(user.isMustChangePassword()).isTrue();
        verify(jwtService, never()).issue(anyLong(), any(), anyBoolean());
    }

    private void customer(Instant expiresAt) {
        user(AppUser.forCustomer(new Customer(3L, "A", LocalDate.of(2000, 1, 1), "001200000001",
                "a@example.com", "0900000001", NOW), passwordEncoder.encode(CURRENT), expiresAt));
    }

    private void user(AppUser newUser) {
        user = newUser;
        ReflectionTestUtils.setField(user, "id", 5L);
        when(appUserRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(user));
        when(appUserRepository.findByCustomerIdForUpdate(3L)).thenReturn(Optional.of(user));
    }
}
