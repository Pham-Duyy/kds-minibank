package com.kds.minibank.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.kds.minibank.TestcontainersConfiguration;
import com.kds.minibank.entity.Account;
import com.kds.minibank.entity.AccountStatus;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/** Kiem tra migration V1 va anh xa Account tren PostgreSQL that. Moi test tu rollback. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class AccountRepositoryTest {

    private static final Instant CREATED = Instant.parse("2026-12-18T02:00:00Z");

    @Autowired
    AccountRepository accountRepository;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    EntityManager entityManager;

    long customerId;

    @BeforeEach
    void setUp() {
        customerId = insertCustomer("001", "a@example.com");
    }

    @Test
    void saveAndFind_returnsAllFields() {
        Long id = accountRepository.saveAndFlush(account("1000000001", 1_500_000L)).getId();
        entityManager.clear(); // buoc doc lai tu database

        Account found = accountRepository.findById(id).orElseThrow();

        assertThat(found.getAccountNumber()).isEqualTo("1000000001");
        assertThat(found.getCustomerId()).isEqualTo(customerId);
        assertThat(found.getBalance()).isEqualTo(1_500_000L);
        assertThat(found.getStatus()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(found.getCreatedAt()).isEqualTo(CREATED);
    }

    @Test
    void br03_negativeBalance_rejectedByDatabase() {
        assertThatThrownBy(() -> accountRepository.saveAndFlush(account("1000000001", -1L)))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_account_balance");
    }

    @Test
    void br11_duplicateAccountNumber_rejectedByDatabase() {
        accountRepository.saveAndFlush(account("1000000001", 0L));

        assertThatThrownBy(() -> accountRepository.saveAndFlush(account("1000000001", 0L)))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uk_account_account_number");
    }

    @Test
    void br09_duplicateEmail_rejectedByDatabase() {
        assertThatThrownBy(() -> insertCustomer("002", "a@example.com"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uk_customer_email");
    }

    @Test
    void br09_duplicateIdNumber_rejectedByDatabase() {
        assertThatThrownBy(() -> insertCustomer("001", "b@example.com"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uk_customer_id_number");
    }

    private Account account(String number, long balance) {
        return new Account(null, number, customerId, balance, AccountStatus.ACTIVE, CREATED);
    }

    private long insertCustomer(String idNumber, String email) {
        return jdbc.queryForObject("""
                INSERT INTO customer (full_name, date_of_birth, id_number, email, phone, created_at)
                VALUES ('Nguyen Van A', DATE '2000-01-01', ?, ?, '0900000000', now())
                RETURNING id
                """, Long.class, idNumber, email);
    }
}
