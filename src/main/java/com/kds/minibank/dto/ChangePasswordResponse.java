package com.kds.minibank.dto;

public record ChangePasswordResponse(String accessToken) {

    /** Khong de token lot vao log. */
    @Override
    public String toString() {
        return "ChangePasswordResponse[accessToken=***]";
    }
}
