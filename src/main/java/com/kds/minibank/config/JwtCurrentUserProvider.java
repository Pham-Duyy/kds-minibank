package com.kds.minibank.config;

import com.kds.minibank.exception.BusinessException;
import com.kds.minibank.exception.ErrorCode;
import com.kds.minibank.repository.AppUserRepository;
import com.kds.minibank.service.CurrentUserProvider;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/** Nguoi goi la subject cua JWT da duoc Security Filter kiem tra chu ky va han. */
@Component
public class JwtCurrentUserProvider implements CurrentUserProvider {

    private final AppUserRepository appUserRepository;

    public JwtCurrentUserProvider(AppUserRepository appUserRepository) {
        this.appUserRepository = appUserRepository;
    }

    @Override
    public long currentUserId() {
        if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken token) {
            long id = Long.parseLong(token.getToken().getSubject());
            // Token con han nhung nguoi dung khong con trong database
            if (appUserRepository.existsById(id)) {
                return id;
            }
        }
        throw new BusinessException(ErrorCode.UNAUTHENTICATED, "Chua dang nhap");
    }
}
