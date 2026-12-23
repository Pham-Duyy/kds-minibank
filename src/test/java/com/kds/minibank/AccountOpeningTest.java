package com.kds.minibank;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import com.kds.minibank.entity.Account;
import com.kds.minibank.entity.AccountStatus;
import com.kds.minibank.entity.UserRole;
import com.kds.minibank.repository.AccountRepository;
import com.kds.minibank.service.JwtService;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

/** UC-04 tu HTTP toi PostgreSQL that. Khong dung @Transactional vi can commit that de test dong thoi. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AccountOpeningTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtService jwtService;

    @Autowired
    AccountRepository accountRepository;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    TransactionTemplate transaction;

    long customerId;

    @BeforeEach
    void setUp() {
        customerId = jdbc.queryForObject("""
                INSERT INTO customer (full_name, date_of_birth, id_number, email, phone, created_at)
                VALUES ('Nguyen Van A', DATE '2000-01-01', '001200000001', 'a@example.com', '0900000001', now())
                RETURNING id
                """, Long.class);
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM account");
        jdbc.update("DELETE FROM customer");
    }

    @Test
    void br11_opensAccountsWithDistinctTenDigitNumbers() throws Exception {
        MockHttpServletResponse first = open(customerId);
        MockHttpServletResponse second = open(customerId);

        assertThat(List.of(first.getStatus(), second.getStatus())).containsOnly(201);
        assertThat(accountRepository.findAll()).hasSize(2).allSatisfy(a -> {
            assertThat(a.getAccountNumber()).matches("[0-9]{10}");
            assertThat(a.getCustomerId()).isEqualTo(customerId);
            assertThat(a.getBalance()).isZero();
            assertThat(a.getStatus()).isEqualTo(AccountStatus.ACTIVE);
        });
        assertThat(JsonPath.<String>read(first.getContentAsString(), "$.accountNumber"))
                .isNotEqualTo(JsonPath.<String>read(second.getContentAsString(), "$.accountNumber"));
    }

    @Test
    void unknownCustomer_returns404() throws Exception {
        MockHttpServletResponse response = open(customerId + 1000);

        assertThat(response.getStatus()).isEqualTo(404);
        assertThat(response.getContentAsString()).contains("CUSTOMER_NOT_FOUND");
    }

    @Test
    void br12_closedAccountIsNotCounted() throws Exception {
        existing(AccountStatus.ACTIVE, AccountStatus.ACTIVE, AccountStatus.CLOSED);

        assertThat(open(customerId).getStatus()).isEqualTo(201);
        assertThat(openAccounts()).isEqualTo(3);
    }

    @Test
    void br12_lockedAccountIsCounted() throws Exception {
        existing(AccountStatus.ACTIVE, AccountStatus.ACTIVE, AccountStatus.LOCKED);

        assertLimitReached(open(customerId));
        assertThat(openAccounts()).isEqualTo(3);
    }

    @Test
    void br12_twoConcurrentRequestsForThirdAccount_onlyOneSucceeds() throws Exception {
        existing(AccountStatus.ACTIVE, AccountStatus.ACTIVE);
        CyclicBarrier start = new CyclicBarrier(2);

        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            List<Future<MockHttpServletResponse>> futures = List.of(
                    pool.submit(() -> openAfter(start)), pool.submit(() -> openAfter(start)));
            List<MockHttpServletResponse> responses = List.of(
                    futures.get(0).get(30, TimeUnit.SECONDS), futures.get(1).get(30, TimeUnit.SECONDS));

            assertThat(responses).extracting(MockHttpServletResponse::getStatus)
                    .containsExactlyInAnyOrder(201, 409);
        }
        assertThat(openAccounts()).isEqualTo(3);
    }

    /**
     * Chung minh co khoa: mot transaction khac dang giu khach hang va mo tai khoan thu 3. API phai cho,
     * roi dem thay du 3. Neu bo khoa, API se dem thay 2 va mo tai khoan thu 4.
     */
    @Test
    void br16_waitsForCustomerLockBeforeCounting() throws Exception {
        existing(AccountStatus.ACTIVE, AccountStatus.ACTIVE);

        try (ExecutorService pool = Executors.newSingleThreadExecutor()) {
            Future<MockHttpServletResponse> request = transaction.execute(status -> {
                jdbc.queryForObject("SELECT id FROM customer WHERE id = ? FOR UPDATE", Long.class, customerId);
                Future<MockHttpServletResponse> pending = pool.submit(() -> open(customerId));
                waitUntilBlockedOrDone(pending);
                assertThat(pending.isDone()).as("API phai cho khoa").isFalse();
                existing(AccountStatus.ACTIVE);
                return pending;
            });

            assertLimitReached(request.get(30, TimeUnit.SECONDS));
        }
        assertThat(openAccounts()).isEqualTo(3);
    }

    private void waitUntilBlockedOrDone(Future<?> pending) {
        Instant deadline = Instant.now().plus(Duration.ofSeconds(20));
        while (!pending.isDone() && Instant.now().isBefore(deadline)) {
            Integer blocked = jdbc.queryForObject(
                    "SELECT count(*) FROM pg_locks WHERE NOT granted", Integer.class);
            if (blocked > 0) {
                return;
            }
            Thread.onSpinWait();
        }
    }

    private MockHttpServletResponse openAfter(CyclicBarrier start) throws Exception {
        start.await(20, TimeUnit.SECONDS);
        return open(customerId);
    }

    private MockHttpServletResponse open(long id) throws Exception {
        return mockMvc.perform(post("/accounts").contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + jwtService.issue(1L, UserRole.TELLER, false))
                .content("{\"customerId\":" + id + "}")).andReturn().getResponse();
    }

    private void existing(AccountStatus... statuses) {
        for (AccountStatus status : statuses) {
            accountRepository.saveAndFlush(new Account(null,
                    Long.toString(accountRepository.nextAccountNumber()), customerId, 0L, status, Instant.now()));
        }
    }

    private long openAccounts() {
        return accountRepository.countByCustomerIdAndStatusNot(customerId, AccountStatus.CLOSED);
    }

    private static void assertLimitReached(MockHttpServletResponse response) throws Exception {
        assertThat(response.getStatus()).isEqualTo(409);
        assertThat(response.getContentAsString()).contains("ACCOUNT_LIMIT_REACHED");
    }
}
