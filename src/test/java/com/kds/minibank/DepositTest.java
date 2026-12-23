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
import java.util.concurrent.CountDownLatch;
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

/** UC-06 tu HTTP toi PostgreSQL that. Khong dung @Transactional vi can commit that de test dong thoi. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class DepositTest {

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
    void deposit_returns201AndAccumulates() throws Exception {
        MockHttpServletResponse first = deposit("k1", 2_000_000);
        MockHttpServletResponse second = deposit("k2", 500_000);

        assertThat(first.getStatus()).isEqualTo(201);
        assertThat(JsonPath.<Integer>read(first.getContentAsString(), "$.accountId")).isEqualTo((int) account);
        assertThat(JsonPath.<String>read(first.getContentAsString(), "$.type")).isEqualTo("DEPOSIT");
        assertThat(JsonPath.<Integer>read(first.getContentAsString(), "$.balanceAfter")).isEqualTo(2_000_000);
        assertThat(JsonPath.<Integer>read(second.getContentAsString(), "$.balanceAfter")).isEqualTo(2_500_000);
        assertThat(balance(account)).isEqualTo(2_500_000);
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = ';', value = {
            "{\"amount\":0};                    INVALID_AMOUNT",
            "{\"amount\":-1};                   INVALID_AMOUNT",
            "{\"amount\":1000000001};           INVALID_AMOUNT",
            "{\"amount\":1000.5};               VALIDATION_ERROR",
            "{\"amount\":99999999999999999999}; VALIDATION_ERROR",
            "{\"amount\":\"abc\"};              VALIDATION_ERROR",
            "{};                                VALIDATION_ERROR",
            "{\"amount\";                       INVALID_JSON"
    })
    void invalidBody_returns400AndWritesNothing(String body, String errorCode) throws Exception {
        assertError(send(request(account, teller, "k1", body)), 400, errorCode);
        assertThat(transactions()).isZero();
    }

    @Test
    void invalidHeadersOrDescription_areRejected() throws Exception {
        String body = "{\"amount\":100}";
        assertError(send(request(account, teller, null, body)), 400, "IDEMPOTENCY_KEY_REQUIRED");
        assertError(send(request(account, teller, "k".repeat(65), body)), 400, "VALIDATION_ERROR");
        assertError(send(request(account, teller, "k1",
                "{\"amount\":100,\"description\":\"" + "x".repeat(256) + "\"}")), 400, "VALIDATION_ERROR");
        assertError(send(request(account, null, "k1", body)), 401, "UNAUTHENTICATED");
        assertError(send(request(account, otherTeller + 1000, "k1", body)), 401, "UNAUTHENTICATED");
        assertError(send(request(account, null, "k1", body).header("Authorization", "Bearer abc")), 401, "UNAUTHENTICATED");
        assertThat(transactions()).isZero();
    }

    @ParameterizedTest
    @EnumSource(value = AccountStatus.class, names = {"LOCKED", "CLOSED"})
    void br02_inactiveAccount_returns409(AccountStatus status) throws Exception {
        setStatus(account, status);

        assertError(deposit("k1", 100), 409, "ACCOUNT_NOT_ACTIVE");
        assertThat(transactions()).isZero();
    }

    @Test
    void unknownAccount_returns404() throws Exception {
        assertError(send(request(otherAccount + 1000, teller, "k1", "{\"amount\":100}")), 404, "ACCOUNT_NOT_FOUND");
    }

    @Test
    void br08_sameKeySameContent_returnsFirstResultOnce() throws Exception {
        MockHttpServletResponse first =
                send(request(account, teller, "k1", "{\"amount\":100,\"description\":\"nop\"}"));
        deposit("k2", 50);

        // Thu tu field va khoang trang khac nhau van la cung noi dung
        MockHttpServletResponse retry =
                send(request(account, teller, "k1", "{ \"description\":\"nop\",  \"amount\":100 }"));

        assertThat(retry.getStatus()).isEqualTo(201);
        assertThat(retry.getContentAsString()).isEqualTo(first.getContentAsString());
        assertThat(balance(account)).isEqualTo(150);
    }

    @Test
    void br08_sameKeyDifferentContent_returns409() throws Exception {
        deposit("k1", 100);

        assertError(deposit("k1", 200), 409, "IDEMPOTENCY_KEY_REUSED");
        assertError(send(request(otherAccount, teller, "k1", "{\"amount\":100}")), 409, "IDEMPOTENCY_KEY_REUSED");
        assertThat(balance(account)).isEqualTo(100);
        assertThat(balance(otherAccount)).isZero();
    }

    @Test
    void br08_failedRequestCanBeRetriedWithSameKey() throws Exception {
        setStatus(account, AccountStatus.LOCKED);
        assertError(deposit("k1", 100), 409, "ACCOUNT_NOT_ACTIVE");
        setStatus(account, AccountStatus.ACTIVE);

        assertThat(deposit("k1", 100).getStatus()).isEqualTo(201);
    }

    @Test
    void br08_keyIsScopedToUser() throws Exception {
        deposit("k1", 100);

        assertThat(send(request(account, otherTeller, "k1", "{\"amount\":100}")).getStatus()).isEqualTo(201);
        assertThat(balance(account)).isEqualTo(200);
    }

    @Test
    void br16_concurrentDeposits_loseNothing() throws Exception {
        List<Callable<MockHttpServletResponse>> calls = new ArrayList<>();
        for (int i = 1; i <= 20; i++) {
            int n = i;
            calls.add(() -> deposit("k" + n, n));
        }

        assertThat(together(calls)).extracting(MockHttpServletResponse::getStatus).containsOnly(201);
        assertThat(balance(account)).isEqualTo(210);
        assertThat(transactions()).isEqualTo(20);
    }

    @Test
    void br08_concurrentSameKey_depositsOnce() throws Exception {
        List<Callable<MockHttpServletResponse>> calls = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            calls.add(() -> deposit("same", 100));
        }

        List<String> bodies = new ArrayList<>();
        for (MockHttpServletResponse response : together(calls)) {
            assertThat(response.getStatus()).isEqualTo(201);
            bodies.add(response.getContentAsString());
        }
        assertThat(bodies).hasSize(10).containsOnly(bodies.get(0));
        assertThat(balance(account)).isEqualTo(100);
    }

    /**
     * Yeu cau gui lai dang cho khoa thi yeu cau dau commit, roi tai khoan bi khoa ngay sau do.
     * Neu khong tra lai key sau khi khoa, yeu cau gui lai se bao ACCOUNT_NOT_ACTIVE du tien da vao.
     */
    @Test
    void br08_retryWaitingForLock_getsFirstResultEvenIfAccountIsNoLongerActive() throws Exception {
        MockHttpServletResponse retry = whileHolding(() -> {
            cashExecutor.deposit(account, 100, null,
                    IdempotentRequest.of(teller, "k1", TransactionType.DEPOSIT, account, 100L, null));
            accountRepository.flush();
            setStatus(account, AccountStatus.LOCKED);
        }, () -> deposit("k1", 100));

        assertThat(retry.getStatus()).isEqualTo(201);
        assertThat(balance(account)).isEqualTo(100);
        assertThat(transactions()).isEqualTo(1);
    }

    /** Khac tai khoan nen khong cho nhau o buoc khoa: UNIQUE trong database la lop chan cuoi. */
    @Test
    void br08_sameKeyOnTwoAccountsConcurrently_uniqueConstraintReturns409() throws Exception {
        MockHttpServletResponse second = whileHolding(() -> {
            cashExecutor.deposit(account, 100, null,
                    IdempotentRequest.of(teller, "k1", TransactionType.DEPOSIT, account, 100L, null));
            accountRepository.flush();
        }, () -> send(request(otherAccount, teller, "k1", "{\"amount\":100}")));

        assertError(second, 409, "IDEMPOTENCY_KEY_REUSED");
        assertThat(balance(account)).isEqualTo(100);
        assertThat(balance(otherAccount)).isZero();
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
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(calls.size())) {
            List<Future<MockHttpServletResponse>> futures = calls.stream().map(call -> pool.submit(() -> {
                start.await();
                return call.call();
            })).toList();
            start.countDown();
            List<MockHttpServletResponse> responses = new ArrayList<>();
            for (Future<MockHttpServletResponse> future : futures) {
                responses.add(future.get(30, TimeUnit.SECONDS));
            }
            return responses;
        }
    }

    private MockHttpServletResponse deposit(String key, long amount) throws Exception {
        return send(request(account, teller, key, "{\"amount\":" + amount + "}"));
    }

    private MockHttpServletResponse send(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request).andReturn().getResponse();
    }

    private MockHttpServletRequestBuilder request(long accountId, Long userId, String key, String body) {
        MockHttpServletRequestBuilder request = post("/accounts/" + accountId + "/deposits")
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
