package com.kds.minibank.entity;

public enum AccountStatus {
    ACTIVE, LOCKED, CLOSED;

    /** Bang chuyen trang thai o SRS muc 5.6. Giu nguyen trang thai cung la khong hop le. */
    public boolean canChangeTo(AccountStatus next) {
        return switch (this) {
            case ACTIVE -> next == LOCKED || next == CLOSED;
            case LOCKED -> next == ACTIVE || next == CLOSED;
            case CLOSED -> false;
        };
    }
}
