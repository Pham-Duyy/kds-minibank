package com.kds.minibank.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** username khong co @ nen khong bao gio trung email cua khach hang. */
public record CreateStaffRequest(
        @NotNull @Pattern(regexp = "[a-z0-9._-]{3,50}") String username,
        @NotBlank @Size(max = 100) String fullName) {
}
