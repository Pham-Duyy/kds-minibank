package com.kds.minibank.config;

import static com.kds.minibank.entity.UserRole.ADMIN;
import static com.kds.minibank.entity.UserRole.CUSTOMER;
import static com.kds.minibank.entity.UserRole.TELLER;

import com.kds.minibank.entity.UserStatus;
import com.kds.minibank.exception.ErrorCode;
import com.kds.minibank.exception.ErrorResponse;
import com.kds.minibank.repository.AppUserRepository;
import com.kds.minibank.service.JwtService;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import tools.jackson.databind.json.JsonMapper;

/** Xac thuc bang JWT va phan quyen theo vai tro (SRS muc 2.3). Quyen so huu do Service kiem tra. */
@Configuration
@EnableConfigurationProperties(JwtProperties.class)
public class SecurityConfig {

    /** Quyen duy nhat cua token con co doi mat khau: khong co vai tro nao nen moi API khac deu tu choi. */
    /**
     * Trinh duyet chi chay script, CSS cua chinh ung dung va chi goi API cung dia chi. Nho vay du lieu
     * nguoi dung nhap khong the thanh ma lay token trong sessionStorage.
     */
    private static final String CONTENT_SECURITY_POLICY = "default-src 'none'; script-src 'self'; "
            + "style-src 'self'; img-src 'self'; font-src 'self'; connect-src 'self'; form-action 'none'; base-uri 'none'; "
            + "frame-ancestors 'none'";

    private static final String PASSWORD_CHANGE_ONLY = "PASSWORD_CHANGE_ONLY";

    private final JsonMapper jsonMapper;
    private final Clock clock;

    public SecurityConfig(JsonMapper jsonMapper, Clock clock) {
        this.jsonMapper = jsonMapper;
        this.clock = clock;
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, AppUserRepository appUserRepository)
            throws Exception {
        String[] staff = {TELLER.name(), ADMIN.name()};
        String[] everyone = {CUSTOMER.name(), TELLER.name(), ADMIN.name()};
        return http
                // Khong dung cookie hay session nen khong can chong CSRF
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(headers -> headers
                        .contentSecurityPolicy(csp -> csp.policyDirectives(CONTENT_SECURITY_POLICY))
                        .referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.NO_REFERRER)))
                .authorizeHttpRequests(requests -> requests
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        // Giao dien web: file tinh, khong chua du lieu. Khong dat API duoi /ui
                        .requestMatchers(HttpMethod.GET, "/", "/index.html", "/ui/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/auth/login").permitAll()
                        .requestMatchers(HttpMethod.POST, "/auth/change-password").authenticated()
                        .requestMatchers("/customers/**").hasAnyRole(staff)
                        .requestMatchers("/staff/**", "/reports/**", "/account-status-logs/**").hasRole(ADMIN.name())
                        .requestMatchers(HttpMethod.GET, "/accounts").hasRole(CUSTOMER.name())
                        .requestMatchers(HttpMethod.POST, "/accounts", "/accounts/{id}/deposits",
                                "/accounts/{id}/withdrawals").hasAnyRole(staff)
                        .requestMatchers(HttpMethod.PATCH, "/accounts/{id}").hasRole(ADMIN.name())
                        .requestMatchers(HttpMethod.POST, "/transfers").hasRole(CUSTOMER.name())
                        .requestMatchers("/recipients/**").hasRole(CUSTOMER.name())
                        .anyRequest().hasAnyRole(everyone))
                .oauth2ResourceServer(server -> server
                        .bearerTokenResolver(bearerTokenResolver())
                        .authenticationEntryPoint(unauthenticated())
                        .accessDeniedHandler(accessDenied())
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(
                                token -> toAuthentication(token, appUserRepository))))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(unauthenticated())
                        .accessDeniedHandler(accessDenied()))
                .build();
    }

    @Bean
    JwtEncoder jwtEncoder(JwtProperties properties) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(properties.key()));
    }

    /** Chi nhan HS256. Khong cho lech gio, vi token do chinh ung dung nay phat bang cung dong ho. */
    @Bean
    JwtDecoder jwtDecoder(JwtProperties properties) {
        JwtTimestampValidator expiry = new JwtTimestampValidator(Duration.ZERO);
        expiry.setClock(clock);
        NimbusJwtDecoder decoder =
                NimbusJwtDecoder.withSecretKey(properties.key()).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(expiry);
        return decoder;
    }

    /** Bo qua token o API dang nhap, neu khong client con giu token het han se khong dang nhap lai duoc. */
    private static BearerTokenResolver bearerTokenResolver() {
        RequestMatcher login = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/auth/login");
        BearerTokenResolver delegate = new DefaultBearerTokenResolver();
        return request -> login.matches(request) ? null : delegate.resolve(request);
    }

    private static AbstractAuthenticationToken toAuthentication(Jwt jwt, AppUserRepository appUserRepository) {
        String role = jwt.getClaimAsString(JwtService.ROLE_CLAIM);
        // BR-20: hoi database o moi request cua TELLER, de khoa nhan vien co hieu luc ngay thay vi cho token
        // het han. Vai tro khac khong khoa duoc nen khong can hoi.
        if (TELLER.name().equals(role)
                && appUserRepository.existsByIdAndStatus(Long.parseLong(jwt.getSubject()), UserStatus.DISABLED)) {
            throw new InvalidBearerTokenException("Nhan vien da bi khoa");
        }
        // Thieu co thi coi nhu con phai doi mat khau, de loi khong thanh cap quyen
        boolean mustChangePassword = !Boolean.FALSE.equals(jwt.getClaim(JwtService.MUST_CHANGE_PASSWORD_CLAIM));
        String authority = mustChangePassword
                ? PASSWORD_CHANGE_ONLY : "ROLE_" + role;
        return new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority(authority)));
    }

    private AuthenticationEntryPoint unauthenticated() {
        return (request, response, e) -> {
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
            write(response, HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHENTICATED,
                    "Chua dang nhap hoac phien dang nhap da het han");
        };
    }

    private AccessDeniedHandler accessDenied() {
        return (request, response, e) -> {
            Authentication caller = SecurityContextHolder.getContext().getAuthentication();
            if (caller != null && caller.getAuthorities().stream()
                    .anyMatch(authority -> PASSWORD_CHANGE_ONLY.equals(authority.getAuthority()))) {
                write(response, HttpStatus.FORBIDDEN, ErrorCode.PASSWORD_CHANGE_REQUIRED,
                        "Phai doi mat khau tam truoc khi dung chuc nang nay");
            } else {
                write(response, HttpStatus.FORBIDDEN, ErrorCode.ACCESS_DENIED,
                        "Khong co quyen dung chuc nang nay");
            }
        };
    }

    /** Loi o Security Filter khong di qua GlobalExceptionHandler nen phai tu ghi dung dinh dang. */
    private void write(HttpServletResponse response, HttpStatus status, ErrorCode code, String message)
            throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        jsonMapper.writeValue(response.getOutputStream(),
                new ErrorResponse(status.value(), code.name(), message, clock.instant()));
    }
}
