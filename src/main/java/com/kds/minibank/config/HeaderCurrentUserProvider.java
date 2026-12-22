package com.kds.minibank.config;

import com.kds.minibank.exception.BusinessException;
import com.kds.minibank.exception.ErrorCode;
import com.kds.minibank.repository.AppUserRepository;
import com.kds.minibank.service.CurrentUserProvider;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

/**
 * TAM THOI cho Sprint 2-3: tin header X-User-Id, ai cung gia mao duoc. Sprint 4 thay bang ban doc JWT
 * tu SecurityContext; khong phai sua Service.
 */
@Component
public class HeaderCurrentUserProvider implements CurrentUserProvider {

    static final String HEADER = "X-User-Id";

    /** Spring tiem proxy, moi lan goi tro toi request cua thread hien tai. */
    private final HttpServletRequest request;
    private final AppUserRepository appUserRepository;

    public HeaderCurrentUserProvider(HttpServletRequest request, AppUserRepository appUserRepository) {
        this.request = request;
        this.appUserRepository = appUserRepository;
    }

    @Override
    public long currentUserId() {
        String value = request.getHeader(HEADER);
        try {
            long id = Long.parseLong(value);
            if (appUserRepository.existsById(id)) {
                return id;
            }
        } catch (NumberFormatException e) {
            // thieu header hoac khong phai so: xu ly nhu chua dang nhap
        }
        throw new BusinessException(ErrorCode.UNAUTHENTICATED, "Chua dang nhap");
    }
}
