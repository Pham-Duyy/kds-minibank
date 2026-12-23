package com.kds.minibank;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import com.kds.minibank.entity.AccountStatus;
import com.kds.minibank.entity.TransactionType;
import com.kds.minibank.entity.UserRole;
import com.kds.minibank.repository.AccountRepository;
import com.kds.minibank.service.CashExecutor;
import com.kds.minibank.service.IdempotentRequest;
import com.kds.minibank.service.JwtService;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

/** UC-07 tu HTTP toi PostgreSQL that. Khong dung @Transactional vi can commit that de test dong thoi. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class WithdrawalTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtService jwtService;

    @Autowired
    AccountRepository accountRepository;

    @Autowired
    CashExecutor cashExecutor;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    TransactionTemplate transaction;

    long teller;
    long otherTeller;
    long account;
    long otherAccount;

    @BeforeEach
    void setUp() {
        teller = user("teller-1");
        otherTeller = user("teller-2");
        long customer = jdbc.queryForObject("""
                INSERT INTO customer (full_name, date_of_birth, id_number, email, phone, created_at)
                VALUES ('Nguyen Van A', DATE '2000-01-01', '001200000001', 'a@example.com', '0900000001', now())
                RETURNING id
                """, Long.class);
        account = account(customer, "9000000001");
        otherAccount = account(customer, "9000000002");
    }

    /** BR-17 duoc kiem tra sau MOI test giao dich, roi moi don du lieu. */
    @AfterEach
    void br17_ledgerMatchesBalances_thenCleanUp() {
        try {
            assertThat(jdbc.queryForList("""
                    SELECT a.id FROM account a
                    WHERE a.balance <> (SELECT COALESCE(SUM(e.amount), 0) FROM account_entry e WHERE e.account_id = a.id)
                       OR a.balance <> COALESCE((SELECT e.balance_after FROM account_entry e
                                                 WHERE e.account_id = a.id ORDER BY e.id DESC LIMIT 1), 0)
                    """, Long.class)).as("tai khoan lech so cai").isEmpty();
        } finally {
            for (String table : List.of("account_entry", "account_transaction", "account", "app_user", "customer")) {
                jdbc.update("DELETE FROM " + table);
            }
        }
    }

    @Test
    void withdraw_returns201AndCanEmptyTheAccount() throws Exception {
        deposit("d1", 500);

        MockHttpServletResponse first = withdraw("w1", 200);
        MockHttpServletResponse second = withdraw("w2", 300);

        assertThat(first.getStatus()).isEqualTo(201);
        assertThat(JsonPath.<Integer>read(first.getContentAsString(), "$.accountId")).isEqualTo((int) account);
        assertThat(JsonPath.<String>read(first.getContentAsString(), "$.type")).isEqualTo("WITHDRAWAL");
        assertThat(JsonPath.<Integer>read(first.getContentAsString(), "$.amount")).isEqualTo(200);
        assertThat(JsonPath.<Integer>read(first.getContentAsString(), "$.balanceAfter")).isEqualTo(300);
        assertThat(second.getStatus()).isEqualTo(201);
        assertThat(balance(account)).isZero();
        assertThat(jdbc.queryForList("SELECT amount FROM account_entry ORDER BY id", Long.class))
                .containsExactly(500L, -200L, -300L);
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM account_transaction
                WHERE type = 'WITHDRAWAL' AND from_account_id = ? AND to_account_id IS NULL AND created_by = ?
                """, Long.class, account, teller)).isEqualTo(2);
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = ';', value = {
            "{\"amount\":0};          INVALID_AMOUNT",
            "{\"amount\":-1};         INVALID_AMOUNT",
            "{\"amount\":1000000001}; INVALID_AMOUNT",
            "{\"amount\":1000.5};     VALIDATION_ERROR",
            "{};                      VALIDATION_ERROR"
    })
    void invalidBody_returns400AndWritesNothing(String body, String errorCode) throws Exception {
        deposit("d1", 500);

        assertError(send(request("withdrawals", account, teller, "w1", body)), 400, errorCode);
        assertUntouched(500);
    }

    @Test
    void invalidHeaders_areRejected() throws Exception {
        deposit("d1", 500);

        assertError(withdraw(null, 100), 400, "IDEMPOTENCY_KEY_REQUIRED");
        assertError(withdraw("k".repeat(65), 100), 400, "VALIDATION_ERROR");
        assertError(send(request("withdrawals", account, null, "w1", body(100))), 401, "UNAUTHENTICATED");
        assertUntouched(500);
    }

    @Test
    void unknownAccount_returns404() throws Exception {
        assertError(send(request("withdrawals", otherAccount + 1000, teller, "w1", body(100))),
                404, "ACCOUNT_NOT_FOUND");
    }

    @ParameterizedTest
    @EnumSource(value = AccountStatus.class, names = {"LOCKED", "CLOSED"})
    void br02_inactiveAccount_returns409(AccountStatus status) throws Exception {
        deposit("d1", 500);
        setStatus(account, status);

        assertError(withdraw("w1", 100), 409, "ACCOUNT_NOT_ACTIVE");
        assertUntouched(500);
    }

    @Test
    void br03_insufficientBalance_returns409AndWritesNothing() throws Exception {
        deposit("d1", 500);

        MockHttpServletResponse response = withdraw("w1", 501);

        assertError(response, 409, "INSUFFICIENT_BALANCE");
        assertThat(JsonPath.<String>read(response.getContentAsString(), "$.message")).doesNotContain("500");
        assertUntouched(500);
    }

    @Test
    void br08_sameKeySameContent_returnsFirstResultOnce() throws Exception {
        deposit("d1", 500);
        MockHttpServletResponse first = withdraw("w1", 100);
        deposit("d2", 50);

        MockHttpServletResponse retry = withdraw("w1", 100);

        assertThat(retry.getStatus()).isEqualTo(201);
        assertThat(retry.getContentAsString()).isEqualTo(first.getContentAsString());
        assertThat(balance(account)).isEqualTo(450);
    }

    @Test
    void br08_sameKeyDifferentContentOrType_returns409() throws Exception {
        deposit("d1", 500);
        withdraw("w1", 100);

        assertError(withdraw("w1", 200), 409, "IDEMPOTENCY_KEY_REUSED");
        // Cung tai khoan, cung so tien, chi khac loai giao dich
        assertError(withdraw("d1", 500), 409, "IDEMPOTENCY_KEY_REUSED");
        assertError(deposit("w1", 100), 409, "IDEMPOTENCY_KEY_REUSED");
        assertThat(balance(account)).isEqualTo(400);
        assertThat(transactions()).isEqualTo(2);
    }

    @Test
    void br08_insufficientBalanceCanBeRetriedWithSameKeyAfterDeposit() throws Exception {
        deposit("d1", 100);
        assertError(withdraw("w1", 300), 409, "INSUFFICIENT_BALANCE");
        deposit("d2", 200);

        assertThat(withdraw("w1", 300).getStatus()).isEqualTo(201);
        assertThat(balance(account)).isZero();
    }

    @Test
    void br03_br16_concurrentWithdrawals_neverOverdraw() throws Exception {
        deposit("d1", 500);
        List<Callable<MockHttpServletResponse>> calls = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            String key = "w" + i;
            calls.add(() -> withdraw(key, 100));
        }

        List<Integer> statuses = new ArrayList<>();
        for (MockHttpServletResponse response : together(calls)) {
            statuses.add(response.getStatus());
            if (response.getStatus() != 201) {
                assertError(response, 409, "INSUFFICIENT_BALANCE");
            }
        }
        assertThat(statuses).filteredOn(status -> status == 201).hasSize(5);
        assertThat(balance(account)).isZero();
        assertThat(transactions()).isEqualTo(6);
    }

    @Test
    void br08_concurrentSameKey_withdrawsOnce() throws Exception {
        // Vua du cho mot lan: neu xu ly lai, yeu cau trung se bao thieu tien
        deposit("d1", 100);
        List<Callable<MockHttpServletResponse>> calls = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            calls.add(() -> withdraw("same", 100));
        }

        List<String> bodies = new ArrayList<>();
        for (MockHttpServletResponse response : together(calls)) {
            assertThat(response.getStatus()).isEqualTo(201);
            bodies.add(response.getContentAsString());
        }
        assertThat(bodies).hasSize(10).containsOnly(bodies.get(0));
        assertThat(balance(account)).isZero();
        assertThat(transactions()).isEqualTo(2);
    }

    @Test
    void br16_concurrentDepositsAndWithdrawals_keepCorrectBalance() throws Exception {
        deposit("d", 1000);
        List<Callable<MockHttpServletResponse>> calls = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            int n = i;
            calls.add(() -> deposit("d" + n, 30));
            calls.add(() -> withdraw("w" + n, 100));
        }

        assertThat(together(calls)).extracting(MockHttpServletResponse::getStatus).containsOnly(201);
        assertThat(balance(account)).isEqualTo(300);
    }

    /** Yeu cau dau rut sach tien trong luc yeu cau gui lai cho khoa: phai tra ket qua cu, khong bao thieu tien. */
    @Test
    void br08_retryWaitingForLock_getsFirstResultEvenIfAccountIsEmptied() throws Exception {
        deposit("d1", 500);

        MockHttpServletResponse retry = whileHolding(() -> {
            cashExecutor.withdraw(account, 500, null,
                    IdempotentRequest.of(teller, "w1", TransactionType.WITHDRAWAL, account, 500L, null));
            accountRepository.flush();
        }, () -> withdraw("w1", 500));

        assertThat(retry.getStatus()).isEqualTo(201);
        assertThat(JsonPath.<Integer>read(retry.getContentAsString(), "$.balanceAfter")).isZero();
        assertThat(balance(account)).isZero();
        assertThat(transactions()).isEqualTo(2);
    }

    /** Chi co giao dich nap ban dau, khong ghi them gi. */
    private void assertUntouched(long expectedBalance) {
        assertThat(balance(account)).isEqualTo(expectedBalance);
        assertThat(transactions()).isEqualTo(1);
    }

    /** Chay work trong mot transaction, gui request, doi toi khi request bi chan roi moi commit. */
    private MockHttpServletResponse whileHolding(Runnable work, Callable<MockHttpServletResponse> call)
            throws Exception {
        try (ExecutorService pool = Executors.newSingleThreadExecutor()) {
            Future<MockHttpServletResponse> request = transaction.execute(status -> {
                work.run();
                Future<MockHttpServletResponse> pending = pool.submit(call);
                Instant deadline = Instant.now().plus(Duration.ofSeconds(20));
                while (!pending.isDone() && Instant.now().isBefore(deadline) && jdbc.queryForObject(
                        "SELECT count(*) FROM pg_locks WHERE NOT granted", Integer.class) == 0) {
                    Thread.onSpinWait();
                }
                assertThat(pending.isDone()).as("request phai dang cho").isFalse();
                return pending;
            });
            return request.get(30, TimeUnit.SECONDS);
        }
    }

    private static List<MockHttpServletResponse> together(List<Callable<MockHttpServletResponse>> calls)
            throws Exception {
        CyclicBarrier start = new CyclicBarrier(calls.size());
        try (ExecutorService pool = Executors.newFixedThreadPool(calls.size())) {
            List<Future<MockHttpServletResponse>> futures = calls.stream().map(call -> pool.submit(() -> {
                start.await(30, TimeUnit.SECONDS);
                return call.call();
            })).toList();
            List<MockHttpServletResponse> responses = new ArrayList<>();
            for (Future<MockHttpServletResponse> future : futures) {
                responses.add(future.get(30, TimeUnit.SECONDS));
            }
            return responses;
        }
    }

    private MockHttpServletResponse deposit(String key, long amount) throws Exception {
        return send(request("deposits", account, teller, key, body(amount)));
    }

    private MockHttpServletResponse withdraw(String key, long amount) throws Exception {
        return send(request("withdrawals", account, teller, key, body(amount)));
    }

    private static String body(long amount) {
        return "{\"amount\":" + amount + "}";
    }

    private MockHttpServletResponse send(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request).andReturn().getResponse();
    }

    private MockHttpServletRequestBuilder request(
            String operation, long accountId, Long userId, String key, String body) {
        MockHttpServletRequestBuilder request = post("/accounts/" + accountId + "/" + operation)
                .contentType(MediaType.APPLICATION_JSON).content(body);
        if (userId != null) {
            request.header("Authorization", "Bearer " + jwtService.issue(userId, UserRole.TELLER, false));
        }
        if (key != null) {
            request.header("Idempotency-Key", key);
        }
        return request;
    }

    private static void assertError(MockHttpServletResponse response, int status, String errorCode)
            throws Exception {
        assertThat(response.getContentAsString()).contains("\"" + errorCode + "\"");
        assertThat(response.getStatus()).isEqualTo(status);
    }

    private long user(String username) {
        return jdbc.queryForObject("""
                INSERT INTO app_user (username, password_hash, role, must_change_password)
                VALUES (?, 'x', 'TELLER', false) RETURNING id
                """, Long.class, username);
    }

    private long account(long customer, String number) {
        return jdbc.queryForObject("""
                INSERT INTO account (account_number, customer_id, balance, status, version, created_at)
                VALUES (?, ?, 0, 'ACTIVE', 0, now()) RETURNING id
                """, Long.class, number, customer);
    }

    private void setStatus(long id, AccountStatus status) {
        jdbc.update("UPDATE account SET status = ? WHERE id = ?", status.name(), id);
    }

    private long balance(long id) {
        return jdbc.queryForObject("SELECT balance FROM account WHERE id = ?", Long.class, id);
    }

    private long transactions() {
        return jdbc.queryForObject("SELECT count(*) FROM account_transaction", Long.class);
    }
}
