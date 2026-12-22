package com.kds.minibank.service;

/** Cho Service biet ai dang goi ma khong phu thuoc HTTP. */
public interface CurrentUserProvider {

    /** Nem UNAUTHENTICATED neu khong xac dinh duoc nguoi goi. */
    long currentUserId();
}
