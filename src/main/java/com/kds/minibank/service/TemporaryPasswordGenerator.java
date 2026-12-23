package com.kds.minibank.service;

import java.security.SecureRandom;
import java.time.Duration;
import org.springframework.stereotype.Component;

@Component
public class TemporaryPasswordGenerator {

    /** BR-19. */
    static final Duration TTL = Duration.ofHours(24);

    private static final int LENGTH = 12;

    /** Bo cac ky tu de nham khi doc cho khach: 0/O, 1/l/I. */
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789";

    private final SecureRandom random = new SecureRandom();

    public String generate() {
        StringBuilder password = new StringBuilder(LENGTH);
        for (int i = 0; i < LENGTH; i++) {
            password.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return password.toString();
    }
}
