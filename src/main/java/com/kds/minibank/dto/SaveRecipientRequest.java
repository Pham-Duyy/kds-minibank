package com.kds.minibank.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SaveRecipientRequest(
        @NotNull @Pattern(regexp = "[0-9]{10}") String accountNumber,
        @NotBlank @Size(max = 50) String nickname) {

    public SaveRecipientRequest {
        nickname = nickname == null ? null : nickname.strip();
    }
}
