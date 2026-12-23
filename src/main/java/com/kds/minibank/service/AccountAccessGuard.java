package com.kds.minibank.service;

import com.kds.minibank.entity.AppUser;
import com.kds.minibank.entity.UserRole;
import com.kds.minibank.exception.BusinessException;
import com.kds.minibank.exception.ErrorCode;
import com.kds.minibank.repository.AccountRepository;
import com.kds.minibank.repository.AppUserRepository;
import java.util.Optional;
import org.springframework.stereotype.Service;

/** Quyen so huu khi XEM du lieu (UC-05, 09, 10): nhan vien xem tat ca, khach chi xem cua minh. */
@Service
public class AccountAccessGuard {

    private final CurrentUserProvider currentUserProvider;
    private final AppUserRepository appUserRepository;
    private final AccountRepository accountRepository;

    public AccountAccessGuard(CurrentUserProvider currentUserProvider, AppUserRepository appUserRepository,
            AccountRepository accountRepository) {
        this.currentUserProvider = currentUserProvider;
        this.appUserRepository = appUserRepository;
        this.accountRepository = accountRepository;
    }

    /** Ma khach hang ma nguoi goi bi gioi han vao; rong neu nguoi goi la nhan vien. */
    public Optional<Long> restrictedToCustomer() {
        AppUser user = appUserRepository.findById(currentUserProvider.currentUserId())
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHENTICATED, "Chua dang nhap"));
        return user.getRole() == UserRole.CUSTOMER ? Optional.of(user.getCustomerId()) : Optional.empty();
    }

    /** Khong ton tai va khong phai cua minh tra cung mot loi, de khong do duoc tai khoan nao ton tai. */
    public void requireReadable(long accountId) {
        restrictedToCustomer().ifPresent(customerId -> {
            if (!accountRepository.existsByIdAndCustomerId(accountId, customerId)) {
                throw denied();
            }
        });
    }

    static BusinessException denied() {
        return new BusinessException(ErrorCode.ACCOUNT_ACCESS_DENIED, "Khong co quyen voi tai khoan nay");
    }
}
