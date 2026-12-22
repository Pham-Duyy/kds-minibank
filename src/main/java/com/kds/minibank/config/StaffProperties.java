package com.kds.minibank.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Tai khoan nhan vien khoi tao, doc tu bien moi truong (SRS muc 5.10). */
@ConfigurationProperties("minibank.staff")
public record StaffProperties(Login admin, Login teller) {

    public record Login(String username, String password) {

        boolean isConfigured() {
            return username != null && !username.isBlank() && password != null && !password.isBlank();
        }

        /** Khong de mat khau lot vao log. */
        @Override
        public String toString() {
            return "Login[username=" + username + ", password=***]";
        }
    }
}
