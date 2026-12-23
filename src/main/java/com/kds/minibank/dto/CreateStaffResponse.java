package com.kds.minibank.dto;

import com.kds.minibank.entity.UserStatus;
import java.time.Instant;

/** temporaryPassword chi xuat hien mot lan, trong response nay (UC-15). */
public record CreateStaffResponse(long id, String username, String fullName, UserStatus status,
        String temporaryPassword, Instant temporaryPasswordExpiresAt) {

    /** Khong de mat khau tam lot vao log. */
    @Override
    public String toString() {
        return "CreateStaffResponse[id=" + id + ", temporaryPassword=***]";
    }
}
