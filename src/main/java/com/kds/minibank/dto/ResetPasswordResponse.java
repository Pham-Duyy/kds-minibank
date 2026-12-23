package com.kds.minibank.dto;

import java.time.Instant;

/** temporaryPassword chi xuat hien mot lan, trong response nay (UC-14). */
public record ResetPasswordResponse(
        String username, String temporaryPassword, Instant temporaryPasswordExpiresAt) {

    /** Khong de mat khau tam lot vao log. */
    @Override
    public String toString() {
        return "ResetPasswordResponse[username=" + username + ", temporaryPassword=***]";
    }
}
