package com.kds.minibank.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** status la String, khong phai enum: Jackson doc so 1 thanh DISABLED (xem ChangeAccountStatusRequest). */
public record ChangeStaffStatusRequest(@NotNull @Pattern(regexp = "ACTIVE|DISABLED") String status) {
}
