package com.kds.minibank.service;

import com.kds.minibank.dto.LoginRequest;
import com.kds.minibank.dto.LoginResponse;
import com.kds.minibank.entity.AppUser;
import com.kds.minibank.exception.BusinessException;
import com.kds.minibank.exception.ErrorCode;
import com.kds.minibank.repository.AppUserRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/** UC-01. Khong dat @Transactional de khong giu ket noi database trong luc bam BCrypt. */
@Service
public class AuthService {

    private final AppUserRepository appUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final Clock clock;
    /** Dung khi username khong ton tai, de thoi gian phan hoi khong cho biet username nao co that. */
    private final String dummyHash;

    public AuthService(AppUserRepository appUserRepository, PasswordEncoder passwordEncoder,
            JwtService jwtService, Clock clock) {
        this.appUserRepository = appUserRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.clock = clock;
        this.dummyHash = passwordEncoder.encode("khong-phai-mat-khau-cua-ai");
    }

    public LoginResponse login(LoginRequest request) {
        // Username cua khach la email da doi ve chu thuong (UC-02); cua nhan vien giu nguyen nhu luc tao
        AppUser user = appUserRepository.findByUsername(request.username())
                .or(() -> appUserRepository.findByUsername(request.username().toLowerCase(Locale.ROOT)))
                .orElse(null);
        boolean passwordMatches = passwordEncoder.matches(
                request.password(), user == null ? dummyHash : user.getPasswordHash());
        if (user == null || !passwordMatches) {
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS, "Sai ten dang nhap hoac mat khau");
        }
        // Chi xet han khi mat khau da dung, neu khong loi nay cho biet tai khoan co ton tai
        if (isTemporaryPasswordExpired(user)) {
            throw new BusinessException(ErrorCode.TEMP_PASSWORD_EXPIRED, "Mat khau tam da het han");
        }
        return new LoginResponse(
                jwtService.issue(user.getId(), user.getRole(), user.isMustChangePassword()),
                user.getRole(), user.isMustChangePassword());
    }

    /** BR-19. Nhan vien khoi tao khong co han (expiresAt = null). */
    private boolean isTemporaryPasswordExpired(AppUser user) {
        Instant expiresAt = user.getTempPasswordExpiresAt();
        return user.isMustChangePassword() && expiresAt != null && !clock.instant().isBefore(expiresAt);
    }
}
