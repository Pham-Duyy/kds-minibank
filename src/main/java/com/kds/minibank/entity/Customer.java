package com.kds.minibank.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "customer")
public class Customer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 100, nullable = false)
    private String fullName;

    /** Ho ten khong dau, chu thuong; PostgreSQL tu tinh (migration V7), chi dung de tim kiem. */
    @Column(nullable = false, insertable = false, updatable = false)
    private String fullNameSearch;

    @Column(nullable = false)
    private LocalDate dateOfBirth;

    @Column(length = 20, nullable = false)
    private String idNumber;

    @Column(length = 100, nullable = false)
    private String email;

    @Column(length = 15, nullable = false)
    private String phone;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected Customer() {
        // JPA
    }

    /** id = null khi tao moi, database se tu sinh. */
    public Customer(Long id, String fullName, LocalDate dateOfBirth, String idNumber,
            String email, String phone, Instant createdAt) {
        this.id = id;
        this.fullName = fullName;
        this.dateOfBirth = dateOfBirth;
        this.idNumber = idNumber;
        this.email = email;
        this.phone = phone;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public String getIdNumber() {
        return idNumber;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
