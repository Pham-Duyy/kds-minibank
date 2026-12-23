package com.kds.minibank.service;

import com.kds.minibank.dto.ChangeStaffStatusRequest;
import com.kds.minibank.dto.CreateStaffRequest;
import com.kds.minibank.dto.CreateStaffResponse;
import com.kds.minibank.dto.PageResponse;
import com.kds.minibank.dto.StaffResponse;
import com.kds.minibank.entity.AppUser;
import com.kds.minibank.entity.UserRole;
import com.kds.minibank.entity.UserStatus;
import com.kds.minibank.exception.BusinessException;
import com.kds.minibank.exception.ErrorCode;
import com.kds.minibank.repository.AppUserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * UC-15, UC-16, UC-17. Chi quan ly TELLER: id cua ADMIN hay cua khach hang duoc coi nhu khong ton tai.
 * Cap lai mat khau (UC-18) nam o PasswordService.
 */
@Service
public class StaffService {

    private static final Logger log = LoggerFactory.getLogger(StaffService.class);

    private final AppUserRepository appUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final TemporaryPasswordGenerator passwordGenerator;
    private final CurrentUserProvider currentUserProvider;
    private final Clock clock;

    public StaffService(AppUserRepository appUserRepository, PasswordEncoder passwordEncoder,
            TemporaryPasswordGenerator passwordGenerator, CurrentUserProvider currentUserProvider, Clock clock) {
        this.appUserRepository = appUserRepository;
        this.passwordEncoder = passwordEncoder;
        this.passwordGenerator = passwordGenerator;
        this.currentUserProvider = currentUserProvider;
        this.clock = clock;
    }

    /** UC-15. */
    @Transactional
    public CreateStaffResponse create(CreateStaffRequest request) {
        long createdBy = currentUserProvider.currentUserId();
        if (appUserRepository.existsByUsername(request.username())) {
            throw usernameTaken();
        }
        String temporaryPassword = passwordGenerator.generate();
        // PostgreSQL luu toi micro giay; cat o day de response giong gia tri trong database
        Instant expiresAt = clock.instant().truncatedTo(ChronoUnit.MICROS).plus(TemporaryPasswordGenerator.TTL);
        AppUser teller = AppUser.forTeller(request.username(), request.fullName().strip(),
                passwordEncoder.encode(temporaryPassword), expiresAt);
        try {
            appUserRepository.saveAndFlush(teller);
        } catch (DataIntegrityViolationException e) {
            // Hai yeu cau cung ten den cung luc. Doi loi o day vi GlobalExceptionHandler hieu trung username
            // la trung email cua khach hang.
            throw usernameTaken();
        }
        log.info("ADMIN {} tao nhan vien {}", createdBy, teller.getId());
        return new CreateStaffResponse(teller.getId(), teller.getUsername(), teller.getFullName(),
                teller.getStatus(), temporaryPassword, expiresAt);
    }

    /** UC-16. */
    @Transactional(readOnly = true)
    public PageResponse<StaffResponse> list(int page, int size) {
        return PageResponse.from(
                appUserRepository.findByRole(UserRole.TELLER, PageRequest.of(page, size, Sort.by("id"))),
                StaffResponse::from);
    }

    /** UC-17. Token da cap bi chan o SecurityConfig (BR-20). */
    @Transactional
    public StaffResponse changeStatus(long staffId, ChangeStaffStatusRequest request) {
        long changedBy = currentUserProvider.currentUserId();
        UserStatus next = UserStatus.valueOf(request.status());

        // Khoa ban ghi truoc, de khong ghi de len mat khau dang duoc doi cung luc (UC-13, UC-18)
        AppUser teller = appUserRepository.findByIdForUpdate(staffId)
                .filter(user -> user.getRole() == UserRole.TELLER)
                .orElseThrow(() -> new BusinessException(ErrorCode.STAFF_NOT_FOUND,
                        "Nhan vien khong ton tai: " + staffId));
        if (teller.getStatus() == next) {
            throw new BusinessException(ErrorCode.INVALID_STATUS_TRANSITION,
                    "Nhan vien dang o trang thai " + next);
        }
        teller.changeStatus(next);
        log.info("ADMIN {} doi trang thai nhan vien {} thanh {}", changedBy, staffId, next);
        return StaffResponse.from(teller);
    }

    private static BusinessException usernameTaken() {
        return new BusinessException(ErrorCode.USERNAME_ALREADY_EXISTS, "Ten dang nhap da duoc su dung");
    }
}
