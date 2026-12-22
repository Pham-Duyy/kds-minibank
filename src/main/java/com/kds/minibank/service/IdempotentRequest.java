package com.kds.minibank.service;

import com.kds.minibank.entity.TransactionType;
import com.kds.minibank.exception.BusinessException;
import com.kds.minibank.exception.ErrorCode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** Danh tinh cua mot yeu cau giao dich: ai gui, key nao, noi dung gi (BR-08). */
public record IdempotentRequest(long userId, String key, String hash) {

    /** content: du lieu da parse, gom ca id tai khoan tren URL; thu tu phai co dinh voi moi loai giao dich. */
    public static IdempotentRequest of(long userId, String key, TransactionType type, Object... content) {
        if (key == null || key.isBlank()) {
            throw new BusinessException(ErrorCode.IDEMPOTENCY_KEY_REQUIRED, "Thieu header Idempotency-Key");
        }
        StringBuilder canonical = new StringBuilder(type.name());
        for (Object value : content) {
            // Ghi kem do dai de hai bo gia tri khac nhau khong bao gio ghep thanh cung mot chuoi
            canonical.append('|');
            if (value != null) {
                String text = value.toString();
                canonical.append(text.length()).append(':').append(text);
            }
        }
        return new IdempotentRequest(userId, key, sha256(canonical.toString()));
    }

    private static String sha256(String text) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
