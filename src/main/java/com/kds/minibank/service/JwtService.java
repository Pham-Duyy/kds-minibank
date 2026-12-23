package com.kds.minibank.service;

import com.kds.minibank.entity.UserRole;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

/** Phat token dang nhap. Viec kiem tra token nam o SecurityConfig. */
@Service
public class JwtService {

    public static final String ROLE_CLAIM = "role";
    public static final String MUST_CHANGE_PASSWORD_CLAIM = "mustChangePassword";
    static final Duration TTL = Duration.ofMinutes(30);

    private final JwtEncoder jwtEncoder;
    private final Clock clock;

    public JwtService(JwtEncoder jwtEncoder, Clock clock) {
        this.jwtEncoder = jwtEncoder;
        this.clock = clock;
    }

    public String issue(long userId, UserRole role, boolean mustChangePassword) {
        Instant now = clock.instant();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(Long.toString(userId))
                .issuedAt(now)
                .expiresAt(now.plus(TTL))
                .claim(ROLE_CLAIM, role.name())
                .claim(MUST_CHANGE_PASSWORD_CLAIM, mustChangePassword)
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
