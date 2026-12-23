package com.kds.minibank.config;

import java.nio.charset.StandardCharsets;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Khoa ky JWT, doc tu bien moi truong JWT_SECRET. */
@ConfigurationProperties("minibank.jwt")
public record JwtProperties(String secret) {

    /** Muc toi thieu cua HS256 (RFC 7518 muc 3.2). */
    private static final int MIN_BYTES = 32;

    /** Thieu hoac ngan qua thi ung dung khong khoi dong; khong tu sinh khoa thay the. */
    SecretKey key() {
        byte[] bytes = secret == null ? new byte[0] : secret.strip().getBytes(StandardCharsets.UTF_8);
        if (bytes.length < MIN_BYTES) {
            throw new IllegalStateException(
                    "Bien moi truong JWT_SECRET bat buoc va phai dai it nhat " + MIN_BYTES + " byte");
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    /** Khong de khoa lot vao log. */
    @Override
    public String toString() {
        return "JwtProperties[secret=***]";
    }
}
