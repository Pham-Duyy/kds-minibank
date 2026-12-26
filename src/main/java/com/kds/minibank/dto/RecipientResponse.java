package com.kds.minibank.dto;

/** maskedName: ten chu tai khoan da che; nickname: ten goi nho do chu danh ba tu dat. */
public record RecipientResponse(long id, String accountNumber, String maskedName, String nickname) {
}
