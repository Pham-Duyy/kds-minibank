package com.kds.minibank.dto;

import com.kds.minibank.entity.UserRole;

public record LoginResponse(String accessToken, UserRole role, boolean mustChangePassword) {

    /** Khong de token lot vao log. */
    @Override
    public String toString() {
        return "LoginResponse[accessToken=***, role=" + role + ", mustChangePassword=" + mustChangePassword + "]";
    }
}
