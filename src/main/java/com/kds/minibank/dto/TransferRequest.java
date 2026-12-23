package com.kds.minibank.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Gioi han so tien (BR-01) do Service kiem tra de tra ma INVALID_AMOUNT. */
public record TransferRequest(
        @NotNull Long fromAccountId,
        @NotNull @Pattern(regexp = "[0-9]{10}") String toAccountNumber,
        @NotNull Long amount,
        @Size(max = 255) String description) {
}
