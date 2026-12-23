package com.kds.minibank.dto;

import com.kds.minibank.entity.AppUser;
import com.kds.minibank.entity.UserStatus;

/** fullName la null voi nhan vien tao tu bien moi truong. */
public record StaffResponse(long id, String username, String fullName, UserStatus status) {

    public static StaffResponse from(AppUser user) {
        return new StaffResponse(user.getId(), user.getUsername(), user.getFullName(), user.getStatus());
    }
}
