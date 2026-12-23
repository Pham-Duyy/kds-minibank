package com.kds.minibank.service;

import com.kds.minibank.dto.ChangePasswordRequest;
import com.kds.minibank.dto.ChangePasswordResponse;
import com.kds.minibank.dto.ResetPasswordResponse;
import com.kds.minibank.entity.AppUser;
import com.kds.minibank.entity.UserRole;
import com.kds.minibank.exception.BusinessException;
import com.kds.minibank.exception.ErrorCode;
import com.kds.minibank.repository.AppUserRepository;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * UC-13, UC-14, UC-18 va cap lai cho ADMIN. Tat ca khoa ban ghi app_user truoc: neu khong, nguoi biet mat khau cu co the doi mat khau
 * cung luc voi viec cap lai va ghi de len mat khau tam vua cap.
 */
@Service
public class PasswordService {

    private static final Logger log = LoggerFactory.getLogger(PasswordService.class);

    private static final int MIN_CHARACTERS = 8;
    /** BCrypt khong bam duoc mat khau dai hon. */
    private static final int MAX_BYTES = 72;

    private final AppUserRepository appUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final TemporaryPasswordGenerator passwordGenerator;
    private final JwtService jwtService;
    private final CurrentUserProvider currentUserProvider;
    private final Clock clock;

    public PasswordService(AppUserRepository appUserRepository, PasswordEncoder passwordEncoder,
            TemporaryPasswordGenerator passwordGenerator, JwtService jwtService,
            CurrentUserProvider currentUserProvider, Clock clock) {
        this.appUserRepository = appUserRepository;
        this.passwordEncoder = passwordEncoder;
        this.passwordGenerator = passwordGenerator;
        this.jwtService = jwtService;
        this.currentUserProvider = currentUserProvider;
        this.clock = clock;
    }

    /** UC-13. */
    @Transactional
    public ChangePasswordResponse change(ChangePasswordRequest request) {
        AppUser user = appUserRepository.findByIdForUpdate(currentUserProvider.currentUserId())
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHENTICATED, "Chua dang nhap"));
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.WRONG_CURRENT_PASSWORD, "Mat khau hien tai khong dung");
        }
        // BR-19: token cap truoc khi mat khau tam het han khong duoc keo dai han do
        if (user.isTemporaryPasswordExpired(clock.instant())) {
            throw new BusinessException(ErrorCode.TEMP_PASSWORD_EXPIRED, "Mat khau tam da het han");
        }
        requireStrong(request.newPassword());
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.WEAK_PASSWORD, "Mat khau moi phai khac mat khau hien tai");
        }
        user.changePassword(passwordEncoder.encode(request.newPassword()));
        return new ChangePasswordResponse(jwtService.issue(user.getId(), user.getRole(), false));
    }

    /** UC-14. Token cu cua khach van dung duoc toi khi het han (SRS muc 9). */
    @Transactional
    public ResetPasswordResponse reset(long customerId) {
        AppUser user = appUserRepository.findByCustomerIdForUpdate(customerId)
                .orElseThrow(() -> new BusinessException(ErrorCode.CUSTOMER_NOT_FOUND,
                        "Khach hang khong ton tai: " + customerId));
        return issueTemporaryPassword(user);
    }

    /** UC-18. Khong mo khoa nhan vien dang bi khoa. */
    @Transactional
    public ResetPasswordResponse resetStaff(long staffId) {
        long resetBy = currentUserProvider.currentUserId();
        AppUser teller = appUserRepository.findByIdForUpdate(staffId)
                .filter(user -> user.getRole() == UserRole.TELLER)
                .orElseThrow(() -> new BusinessException(ErrorCode.STAFF_NOT_FOUND,
                        "Nhan vien khong ton tai: " + staffId));
        ResetPasswordResponse reset = issueTemporaryPassword(teller);
        log.info("ADMIN {} cap lai mat khau nhan vien {}", resetBy, staffId);
        return reset;
    }

    /**
     * Cap lai cho ADMIN, chi goi tu dong lenh tren may chu (SRS muc 5.10). Khong dung BusinessException vi
     * loi o day khong bao gio toi client HTTP.
     */
    @Transactional
    public ResetPasswordResponse resetAdmin() {
        List<AppUser> admins = appUserRepository.findByRoleForUpdate(UserRole.ADMIN);
        if (admins.size() != 1) {
            throw new IllegalStateException("Can dung mot tai khoan ADMIN, hien co " + admins.size());
        }
        ResetPasswordResponse reset = issueTemporaryPassword(admins.getFirst());
        log.warn("Cap lai mat khau ADMIN, id {}", admins.getFirst().getId());
        return reset;
    }

    private ResetPasswordResponse issueTemporaryPassword(AppUser user) {
        // PostgreSQL luu toi micro giay; cat o day de response giong gia tri trong database
        Instant expiresAt = clock.instant().truncatedTo(ChronoUnit.MICROS).plus(TemporaryPasswordGenerator.TTL);
        String temporaryPassword = passwordGenerator.generate();
        user.resetPassword(passwordEncoder.encode(temporaryPassword), expiresAt);
        return new ResetPasswordResponse(user.getUsername(), temporaryPassword, expiresAt);
    }

    private static void requireStrong(String password) {
        if (password.codePointCount(0, password.length()) < MIN_CHARACTERS
                || password.codePoints().noneMatch(Character::isLetter)
                || password.codePoints().noneMatch(Character::isDigit)) {
            throw new BusinessException(ErrorCode.WEAK_PASSWORD,
                    "Mat khau moi phai co it nhat " + MIN_CHARACTERS + " ky tu, gom ca chu va so");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw new BusinessException(ErrorCode.WEAK_PASSWORD,
                    "Mat khau moi qua dai, toi da " + MAX_BYTES + " byte");
        }
    }
}
