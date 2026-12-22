package com.kds.minibank.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Dung chung cho nap va rut. Gioi han so tien (BR-01) do Service kiem tra de tra ma INVALID_AMOUNT. */
public record CashRequest(@NotNull Long amount, @Size(max = 255) String description) {
}
