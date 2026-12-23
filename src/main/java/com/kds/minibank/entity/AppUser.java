package com.kds.minibank.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Tai khoan dang nhap cua khach hang va nhan vien. */
@Entity
@Table(name = "app_user")
public class AppUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 100, nullable = false)
    private String username;

    @Column(length = 100, nullable = false)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(length = 10, nullable = false)
    private UserRole role;

    /** null voi nhan vien. */
    private Long customerId;

    @Column(nullable = false)
    private boolean mustChangePassword;

    /** null voi tai khoan nhan vien khoi tao (BR-19). */
    private Instant tempPasswordExpiresAt;

    /** null voi khach hang (ten o bang customer) va nhan vien khoi tao. */
    @Column(length = 100)
    private String fullName;

    @Enumerated(EnumType.STRING)
    @Column(length = 10, nullable = false)
    private UserStatus status;

    protected AppUser() {
        // JPA
    }

    private AppUser(String username, String passwordHash, UserRole role, Long customerId,
            boolean mustChangePassword, Instant tempPasswordExpiresAt) {
        this.username = username;
        this.passwordHash = passwordHash;
        this.role = role;
        this.customerId = customerId;
        this.mustChangePassword = mustChangePassword;
        this.tempPasswordExpiresAt = tempPasswordExpiresAt;
        this.status = UserStatus.ACTIVE;
    }

    /** Dang nhap cua khach: username = email, dung mat khau tam (UC-02, BR-19). */
    public static AppUser forCustomer(Customer customer, String tempPasswordHash, Instant expiresAt) {
        return new AppUser(customer.getEmail(), tempPasswordHash, UserRole.CUSTOMER,
                customer.getId(), true, expiresAt);
    }

    /** Nhan vien khoi tao: phai doi mat khau nhung khong co han, de khong bi khoa ngoai (BR-19). */
    public static AppUser forStaff(String username, String passwordHash, UserRole role) {
        return new AppUser(username, passwordHash, role, null, true, null);
    }

    /** Giao dich vien do ADMIN tao, dung mat khau tam (UC-15, BR-19). */
    public static AppUser forTeller(String username, String fullName, String tempPasswordHash, Instant expiresAt) {
        AppUser teller = new AppUser(username, tempPasswordHash, UserRole.TELLER, null, true, expiresAt);
        teller.fullName = fullName;
        return teller;
    }

    /** UC-17. */
    public void changeStatus(UserStatus next) {
        this.status = next;
    }

    /** UC-13: mat khau do chinh nguoi dung dat, khong con han. */
    public void changePassword(String newPasswordHash) {
        this.passwordHash = newPasswordHash;
        this.mustChangePassword = false;
        this.tempPasswordExpiresAt = null;
    }

    /** UC-14: mat khau tam moi, phai doi truoc khi dung chuc nang khac. */
    public void resetPassword(String tempPasswordHash, Instant expiresAt) {
        this.passwordHash = tempPasswordHash;
        this.mustChangePassword = true;
        this.tempPasswordExpiresAt = expiresAt;
    }

    /** BR-19. Nhan vien khoi tao khong co han (expiresAt = null). */
    public boolean isTemporaryPasswordExpired(Instant now) {
        return mustChangePassword && tempPasswordExpiresAt != null && !now.isBefore(tempPasswordExpiresAt);
    }

    public Long getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public UserRole getRole() {
        return role;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public boolean isMustChangePassword() {
        return mustChangePassword;
    }

    public Instant getTempPasswordExpiresAt() {
        return tempPasswordExpiresAt;
    }

    public String getFullName() {
        return fullName;
    }

    public UserStatus getStatus() {
        return status;
    }
}
