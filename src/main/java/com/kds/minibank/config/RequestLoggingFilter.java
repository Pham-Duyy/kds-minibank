package com.kds.minibank.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.security.autoconfigure.web.servlet.SecurityFilterProperties;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.context.RequestAttributeSecurityContextRepository;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Ghi mot dong log cho moi request (SRS muc 9). Nam ngay ben ngoai Security Filter de ghi duoc ca request
 * bi chan voi 401, 403. Khong doc body, header hay query, nen mat khau va token khong the lot vao log.
 */
@Component
@Order(SecurityFilterProperties.DEFAULT_FILTER_ORDER - 1)
public class RequestLoggingFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RequestLoggingFilter.class);
    private static final String ANONYMOUS = "anonymous";

    private final RequestAttributeSecurityContextRepository securityContexts =
            new RequestAttributeSecurityContextRepository();

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long start = System.nanoTime();
        boolean completed = false;
        try {
            chain.doFilter(request, response);
            completed = true;
        } finally {
            // Loi thoat ra ngoai: response van mang status 200, server se doi thanh 500 sau filter nay
            int status = completed ? response.getStatus() : HttpStatus.INTERNAL_SERVER_ERROR.value();
            // getRequestURI chua giai ma (%0A van la %0A), nen khong chen duoc dong log gia
            log.info("user={} {} {} status={} time={}ms", caller(request), request.getMethod(),
                    request.getRequestURI(), status, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start));
        }
    }

    /** SecurityContextHolder da bi Security Filter xoa khi ra toi day; ban luu trong request thi con. */
    private String caller(HttpServletRequest request) {
        return securityContexts.loadDeferredContext(request).get().getAuthentication()
                instanceof JwtAuthenticationToken token ? token.getName() : ANONYMOUS;
    }
}
