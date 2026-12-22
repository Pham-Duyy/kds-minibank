package com.kds.minibank.dto;

import jakarta.validation.constraints.NotNull;

public record OpenAccountRequest(@NotNull Long customerId) {
}
