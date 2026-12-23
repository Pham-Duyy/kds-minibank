package com.kds.minibank.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Do manh cua newPassword do PasswordService kiem tra, vi co ma loi rieng (WEAK_PASSWORD). */
public record ChangePasswordRequest(@NotBlank String currentPassword, @NotNull String newPassword) {

    /** Khong de mat khau lot vao log. */
    @Override
    public String toString() {
        return "ChangePasswordRequest[currentPassword=***, newPassword=***]";
    }
}
