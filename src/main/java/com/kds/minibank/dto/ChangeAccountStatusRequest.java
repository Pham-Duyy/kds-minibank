package com.kds.minibank.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * status la String, khong phai enum: Jackson doc so 2 thanh gia tri thu ba cua enum (CLOSED),
 * nen mot loi go co the dong han tai khoan.
 */
public record ChangeAccountStatusRequest(
        @NotNull @Pattern(regexp = "ACTIVE|LOCKED|CLOSED") String status,
        @NotBlank @Size(max = 255) String reason) {
}
