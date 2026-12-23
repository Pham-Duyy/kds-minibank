package com.kds.minibank.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kds.minibank.dto.ChangeStaffStatusRequest;
import com.kds.minibank.dto.CreateStaffRequest;
import com.kds.minibank.dto.CreateStaffResponse;
import com.kds.minibank.entity.AppUser;
import com.kds.minibank.entity.UserRole;
import com.kds.minibank.entity.UserStatus;
import com.kds.minibank.exception.BusinessException;
import com.kds.minibank.exception.ErrorCode;
import com.kds.minibank.repository.AppUserRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

class StaffServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-23T02:00:00Z");

    final AppUserRepository appUserRepository = mock(AppUserRepository.class);
    final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
    final StaffService service = new StaffService(appUserRepository, passwordEncoder,
            new TemporaryPasswordGenerator(), () -> 1L, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void br19_create_issuesTemporaryPasswordFor24Hours() {
        AppUser[] saved = new AppUser[1];
        when(appUserRepository.saveAndFlush(any())).thenAnswer(call -> {
            saved[0] = call.getArgument(0);
            ReflectionTestUtils.setField(saved[0], "id", 7L);
            return saved[0];
        });

        CreateStaffResponse response = service.create(new CreateStaffRequest("lan", " Lan "));

        assertThat(response.id()).isEqualTo(7L);
        assertThat(response.fullName()).isEqualTo("Lan");
        assertThat(response.temporaryPasswordExpiresAt()).isEqualTo(NOW.plus(Duration.ofHours(24)));
        assertThat(saved[0].getRole()).isEqualTo(UserRole.TELLER);
        assertThat(saved[0].getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(saved[0].isMustChangePassword()).isTrue();
        assertThat(saved[0].getTempPasswordExpiresAt()).isEqualTo(NOW.plus(Duration.ofHours(24)));
        assertThat(passwordEncoder.matches(response.temporaryPassword(), saved[0].getPasswordHash())).isTrue();
        assertThat(response.toString()).doesNotContain(response.temporaryPassword());
    }

    @Test
    void create_usernameTaken_isRejectedBeforeAndDuringTheInsert() {
        when(appUserRepository.existsByUsername("lan")).thenReturn(true, false);
        when(appUserRepository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("trung"));
        ThrowingCallable create = () -> service.create(new CreateStaffRequest("lan", "Lan"));

        assertRejected(create, ErrorCode.USERNAME_ALREADY_EXISTS);
        verify(appUserRepository, never()).saveAndFlush(any());
        assertRejected(create, ErrorCode.USERNAME_ALREADY_EXISTS);
    }

    @Test
    void br20_changeStatus_togglesAndRejectsTheSameStatus() {
        AppUser teller = AppUser.forTeller("lan", "Lan", "bam", NOW);
        ReflectionTestUtils.setField(teller, "id", 7L);
        when(appUserRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(teller));

        assertRejected(() -> change(7L, "ACTIVE"), ErrorCode.INVALID_STATUS_TRANSITION);
        change(7L, "DISABLED");
        assertThat(teller.getStatus()).isEqualTo(UserStatus.DISABLED);
        assertRejected(() -> change(7L, "DISABLED"), ErrorCode.INVALID_STATUS_TRANSITION);
        change(7L, "ACTIVE");
        assertThat(teller.getStatus()).isEqualTo(UserStatus.ACTIVE);
    }

    @Test
    void changeStatus_adminOrUnknown_isNotFound() {
        AppUser admin = AppUser.forStaff("admin", "bam", UserRole.ADMIN);
        when(appUserRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(admin));

        assertRejected(() -> change(1L, "DISABLED"), ErrorCode.STAFF_NOT_FOUND);
        assertRejected(() -> change(99L, "DISABLED"), ErrorCode.STAFF_NOT_FOUND);
        assertThat(admin.getStatus()).isEqualTo(UserStatus.ACTIVE);
    }

    private void change(long id, String status) {
        service.changeStatus(id, new ChangeStaffStatusRequest(status));
    }

    private static void assertRejected(ThrowingCallable call, ErrorCode expected) {
        assertThatThrownBy(call).isInstanceOfSatisfying(BusinessException.class,
                e -> assertThat(e.getCode()).isEqualTo(expected));
    }
}
