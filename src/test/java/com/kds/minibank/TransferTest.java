package com.kds.minibank;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import com.kds.minibank.entity.AccountStatus;
import com.kds.minibank.entity.TransactionType;
import com.kds.minibank.entity.UserRole;
import com.kds.minibank.repository.AccountRepository;
import com.kds.minibank.service.IdempotentRequest;
import com.kds.minibank.service.JwtService;
import com.kds.minibank.service.TransferExecutor;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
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
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

/** UC-08 tu HTTP toi PostgreSQL that. Khong dung @Transactional vi can commit that de test dong thoi. */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, TransferTest.ClockConfiguration.class})
class TransferTest {

    private static final Instant NOON = Instant.parse("2026-12-23T05:00:00Z");
    private static final String A = "9000000001";
    private static final String A2 = "9000000002";
    private static final String B = "9000000003";
    private static final String C = "9000000004";

    /** Dong ho dat duoc gio, de test ranh gioi ngay khong phu thuoc luc chay. */
    static class MutableClock extends Clock {

        volatile Instant now = NOON;

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            throw new UnsupportedOperationException();
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class ClockConfiguration {

        @Bean
        @Primary
        MutableClock mutableClock() {
            return new MutableClock();
        }
    }

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtService jwtService;

    @Autowired
    MutableClock clock;

    @Autowired
    AccountRepository accountRepository;

    @Autowired
    TransferExecutor transferExecutor;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    TransactionTemplate transaction;

    long teller;
    long alice;
    long bob;
    /** a, a2 cua Alice; b, c cua Bob. */
    long a;
    long a2;
    long b;
    long c;

    @BeforeEach
    void setUp() {
        clock.now = NOON;
        teller = user("teller-1", "TELLER", null);
        long aliceCustomer = customer("001200000001", "alice@example.com");
        long bobCustomer = customer("001200000002", "bob@example.com");
        alice = user("alice@example.com", "CUSTOMER", aliceCustomer);
        bob = user("bob@example.com", "CUSTOMER", bobCustomer);
        a = account(aliceCustomer, A);
        a2 = account(aliceCustomer, A2);
        b = account(bobCustomer, B);
        c = account(bobCustomer, C);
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
            assertThat(jdbc.queryForList("""
                    SELECT t.id FROM account_transaction t JOIN account_entry e ON e.transaction_id = t.id
                    WHERE t.type = 'TRANSFER' GROUP BY t.id HAVING count(*) <> 2 OR SUM(e.amount) <> 0
                    """, Long.class)).as("lan chuyen khong can").isEmpty();
        } finally {
            for (String table : List.of("account_entry", "account_transaction", "account", "app_user", "customer")) {
                jdbc.update("DELETE FROM " + table);
            }
        }
    }

    @Test
    void br05_br06_br15_transfer_returns201AndMovesExactAmount() throws Exception {
        deposit(a, "d1", 500);

        MockHttpServletResponse response = transfer("t1", a, B, 200);

        assertThat(response.getStatus()).isEqualTo(201);
        String json = response.getContentAsString();
        assertThat(JsonPath.<String>read(json, "$.type")).isEqualTo("TRANSFER");
        assertThat(JsonPath.<Integer>read(json, "$.fromAccountId")).isEqualTo((int) a);
        assertThat(JsonPath.<String>read(json, "$.toAccountNumber")).isEqualTo(B);
        assertThat(JsonPath.<Integer>read(json, "$.amount")).isEqualTo(200);
        assertThat(JsonPath.<Integer>read(json, "$.balanceAfter")).isEqualTo(300);
        assertThat(balance(a)).isEqualTo(300);
        assertThat(balance(b)).isEqualTo(200);
        assertThat(transfers()).isEqualTo(1);
    }

    @Test
    void br03_wholeBalance_canBeTransferred() throws Exception {
        deposit(a, "d1", 500);

        assertThat(transfer("t1", a, B, 500).getStatus()).isEqualTo(201);
        assertThat(balance(a)).isZero();
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = ';', value = {
            "0;          INVALID_AMOUNT",
            "-1;         INVALID_AMOUNT",
            "1000000001; INVALID_AMOUNT",
            "1000.5;     VALIDATION_ERROR",
            "null;       VALIDATION_ERROR"
    })
    void br01_invalidAmount_returns400(String amount, String errorCode) throws Exception {
        deposit(a, "d1", 500);

        assertError(send(alice, "t1", body(a, B, amount)), 400, errorCode);
        assertUntouched(500);
    }

    @Test
    void invalidHeadersOrDestinationFormat_areRejected() throws Exception {
        deposit(a, "d1", 500);

        assertError(transfer(null, a, B, 100), 400, "IDEMPOTENCY_KEY_REQUIRED");
        assertError(transfer("k".repeat(65), a, B, 100), 400, "VALIDATION_ERROR");
        assertError(transfer("t1", a, "900000003", 100), 400, "VALIDATION_ERROR");
        assertError(send(null, "t1", body(a, B, "100")), 401, "UNAUTHENTICATED");
        assertUntouched(500);
    }

    @Test
    void br04_transferToSameAccount_returns400() throws Exception {
        deposit(a, "d1", 500);

        assertError(transfer("t1", a, A, 100), 400, "SAME_ACCOUNT_TRANSFER");
        assertUntouched(500);
    }

    @Test
    void sourceNotOwnedOrUnknownOrCalledByStaff_returns403() throws Exception {
        deposit(a, "d1", 500);

        assertError(send(bob, "t1", body(a, B, "100")), 403, "ACCOUNT_ACCESS_DENIED");
        assertError(send(bob, "t2", body(c + 1000, B, "100")), 403, "ACCOUNT_ACCESS_DENIED");
        assertError(send(teller, "t3", body(a, B, "100")), 403, "ACCESS_DENIED");
        assertUntouched(500);
    }

    @Test
    void unknownDestination_returns404() throws Exception {
        deposit(a, "d1", 500);

        assertError(transfer("t1", a, "9999999999", 100), 404, "DESTINATION_ACCOUNT_NOT_FOUND");
        assertUntouched(500);
    }

    @ParameterizedTest
    @CsvSource({"true, LOCKED", "true, CLOSED", "false, LOCKED", "false, CLOSED"})
    void br02_eitherAccountInactive_returns409WithSameMessage(boolean source, AccountStatus status) throws Exception {
        deposit(a, "d1", 500);
        setStatus(source ? a : b, status);

        MockHttpServletResponse response = transfer("t1", a, B, 100);

        assertError(response, 409, "ACCOUNT_NOT_ACTIVE");
        assertThat(JsonPath.<String>read(response.getContentAsString(), "$.message"))
                .isEqualTo("Mot trong hai tai khoan dang bi khoa hoac da dong");
        assertUntouched(500);
    }

    @Test
    void br03_oneDongShort_returns409AndWritesNothing() throws Exception {
        deposit(a, "d1", 500);

        MockHttpServletResponse response = transfer("t1", a, B, 501);

        assertError(response, 409, "INSUFFICIENT_BALANCE");
        assertThat(JsonPath.<String>read(response.getContentAsString(), "$.message")).doesNotContain("500");
        assertUntouched(500);
    }

    /** Ben dich tran so khi cong tien, sau khi ben nguon da bi tru: ca hai phai duoc hoan tac. */
    @Test
    void br05_failureHalfway_rollsBackBothSides() throws Exception {
        deposit(a, "d1", 500);
        long filler = jdbc.queryForObject("""
                INSERT INTO account_transaction
                    (type, to_account_id, amount, created_by, idempotency_key, request_hash, created_at)
                VALUES ('DEPOSIT', ?, ?, ?, 'filler', 'x', now()) RETURNING id
                """, Long.class, b, Long.MAX_VALUE, teller);
        jdbc.update("""
                INSERT INTO account_entry (transaction_id, account_id, amount, balance_after, created_at)
                VALUES (?, ?, ?, ?, now())
                """, filler, b, Long.MAX_VALUE, Long.MAX_VALUE);
        jdbc.update("UPDATE account SET balance = ? WHERE id = ?", Long.MAX_VALUE, b);

        assertError(transfer("t1", a, B, 100), 500, "INTERNAL_ERROR");

        assertThat(balance(a)).isEqualTo(500);
        assertThat(balance(b)).isEqualTo(Long.MAX_VALUE);
        assertThat(transfers()).isZero();
    }

    @Test
    void br07_limitIsPerSourceAccountAndIgnoresWithdrawalsAndIncomingMoney() throws Exception {
        deposit(a, "d1", 200_000_000);
        deposit(a2, "d2", 1000);
        deposit(b, "d3", 50_000_000);
        // Tien rut va tien nhan vao khong tinh
        assertThat(cash("withdrawals", a, "w1", 30_000_000).getStatus()).isEqualTo(201);
        assertThat(send(bob, "t0", body(b, A, "50000000")).getStatus()).isEqualTo(201);

        assertThat(transfer("t1", a, B, 20_000_000).getStatus()).isEqualTo(201);
        // Chuyen giua hai tai khoan cua cung mot khach van tinh
        assertThat(transfer("t2", a, A2, 29_999_999).getStatus()).isEqualTo(201);
        assertError(transfer("t3", a, B, 2), 409, "DAILY_LIMIT_EXCEEDED");
        assertThat(transfer("t4", a, B, 1).getStatus()).isEqualTo(201);
        assertError(transfer("t5", a, B, 1), 409, "DAILY_LIMIT_EXCEEDED");

        assertThat(transfer("t6", a2, B, 1000).getStatus()).isEqualTo(201);
        assertThat(balance(a)).isEqualTo(170_000_000);
    }

    @Test
    void br07_br18_limitResetsAtMidnightVietnamTime() throws Exception {
        deposit(a, "d1", 200_000_000);

        // 00:00 ngay 23/12: dau ngay da tinh vao ngay 23
        clock.now = Instant.parse("2026-12-22T17:00:00Z");
        assertThat(transfer("t1", a, B, 20_000_000).getStatus()).isEqualTo(201);
        // 23:59:59.999999 ngay 23/12
        clock.now = Instant.parse("2026-12-23T16:59:59.999999Z");
        assertThat(transfer("t2", a, B, 30_000_000).getStatus()).isEqualTo(201);
        assertError(transfer("t3", a, B, 1), 409, "DAILY_LIMIT_EXCEEDED");

        // 00:00 ngay 24/12: han muc moi, dung lai duoc key vua bi loi
        clock.now = Instant.parse("2026-12-23T17:00:00Z");
        assertThat(transfer("t3", a, B, 1).getStatus()).isEqualTo(201);
        assertThat(transfer("t4", a, B, 49_999_999).getStatus()).isEqualTo(201);
        assertError(transfer("t5", a, B, 1), 409, "DAILY_LIMIT_EXCEEDED");
    }

    @Test
    void br08_sameKeySameContent_returnsFirstResultOnce() throws Exception {
        deposit(a, "d1", 500);
        MockHttpServletResponse first = transfer("t1", a, B, 100);
        deposit(a, "d2", 50);

        // Doi thu tu field: van la cung noi dung
        MockHttpServletResponse retry = send(alice, "t1",
                "{\"amount\":100, \"toAccountNumber\":\"" + B + "\", \"fromAccountId\":" + a + "}");

        assertThat(retry.getStatus()).isEqualTo(201);
        assertThat(retry.getContentAsString()).isEqualTo(first.getContentAsString());
        assertThat(balance(a)).isEqualTo(450);
        assertThat(balance(b)).isEqualTo(100);
    }

    @Test
    void br08_sameKeyDifferentContent_returns409() throws Exception {
        deposit(a, "d1", 500);
        deposit(a2, "d2", 500);
        transfer("t1", a, B, 100);

        assertError(transfer("t1", a, B, 101), 409, "IDEMPOTENCY_KEY_REUSED");
        assertError(transfer("t1", a, C, 100), 409, "IDEMPOTENCY_KEY_REUSED");
        assertError(transfer("t1", a2, B, 100), 409, "IDEMPOTENCY_KEY_REUSED");
        assertThat(transfers()).isEqualTo(1);
    }

    @Test
    void br08_failedTransferCanBeRetriedWithSameKey() throws Exception {
        deposit(a, "d1", 100);
        assertError(transfer("t1", a, B, 300), 409, "INSUFFICIENT_BALANCE");
        deposit(a, "d2", 200);

        assertThat(transfer("t1", a, B, 300).getStatus()).isEqualTo(201);
        assertThat(balance(a)).isZero();
    }

    /** Tu POST /transfers toi UC-09 va UC-10. */
    @Test
    void transferAppearsInBothHistoriesAndInDetail() throws Exception {
        deposit(a, "d1", 500);
        int id = JsonPath.read(transfer("t1", a, B, 200).getContentAsString(), "$.transactionId");

        String sender = read("/accounts/" + a + "/transactions?month=2026-12");
        String receiver = read("/accounts/" + b + "/transactions?month=2026-12");
        String detail = read("/transactions/" + id);

        assertThat(JsonPath.<List<Integer>>read(sender, "$.items[*].amount")).containsExactly(-200, 500);
        assertThat(JsonPath.<Integer>read(sender, "$.items[0].transactionId")).isEqualTo(id);
        assertThat(JsonPath.<Integer>read(sender, "$.items[0].balanceAfter")).isEqualTo(300);
        assertThat(JsonPath.<List<Integer>>read(receiver, "$.items[*].amount")).containsExactly(200);
        assertThat(JsonPath.<Integer>read(receiver, "$.items[0].balanceAfter")).isEqualTo(200);
        assertThat(JsonPath.<String>read(detail, "$.type")).isEqualTo("TRANSFER");
        assertThat(JsonPath.<String>read(detail, "$.from.accountNumber")).isEqualTo(A);
        assertThat(JsonPath.<Integer>read(detail, "$.from.balanceAfter")).isEqualTo(300);
        assertThat(JsonPath.<String>read(detail, "$.to.accountNumber")).isEqualTo(B);
        assertThat(JsonPath.<Integer>read(detail, "$.to.balanceAfter")).isEqualTo(200);
    }

    @Test
    void br03_br16_concurrentTransfers_neverOverdraw() throws Exception {
        deposit(a, "d1", 500);
        List<Callable<MockHttpServletResponse>> calls = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            String key = "t" + i;
            String to = i % 2 == 0 ? B : C;
            calls.add(() -> transfer(key, a, to, 100));
        }

        assertSuccessesAndErrors(together(calls), 5, "INSUFFICIENT_BALANCE");
        assertThat(balance(a)).isZero();
        assertThat(balance(b) + balance(c)).isEqualTo(500);
    }

    @Test
    void br07_br16_concurrentTransfers_neverExceedDailyLimit() throws Exception {
        deposit(a, "d1", 200_000_000);
        List<Callable<MockHttpServletResponse>> calls = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            String key = "t" + i;
            String to = i % 2 == 0 ? B : C;
            calls.add(() -> transfer(key, a, to, 10_000_000));
        }

        assertSuccessesAndErrors(together(calls), 5, "DAILY_LIMIT_EXCEEDED");
        assertThat(balance(a)).isEqualTo(150_000_000);
    }

    @RepeatedTest(5)
    void br16_oppositeTransfers_doNotDeadlock() throws Exception {
        deposit(a, "d1", 10_000);
        deposit(b, "d2", 10_000);
        List<Callable<MockHttpServletResponse>> calls = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            int n = i;
            calls.add(() -> transfer("ab" + n, a, B, 100));
            calls.add(() -> send(bob, "ba" + n, body(b, A, "70")));
        }

        assertThat(together(calls)).extracting(MockHttpServletResponse::getStatus).containsOnly(201);
        assertThat(balance(a)).isEqualTo(9_700);
        assertThat(balance(b)).isEqualTo(10_300);
    }

    @Test
    void br08_concurrentSameKey_transfersOnce() throws Exception {
        // Vua du cho mot lan: neu xu ly lai, yeu cau trung se bao thieu tien
        deposit(a, "d1", 100);
        List<Callable<MockHttpServletResponse>> calls = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            calls.add(() -> transfer("same", a, B, 100));
        }

        List<String> bodies = new ArrayList<>();
        for (MockHttpServletResponse response : together(calls)) {
            assertThat(response.getStatus()).isEqualTo(201);
            bodies.add(response.getContentAsString());
        }
        assertThat(bodies).hasSize(10).containsOnly(bodies.get(0));
        assertThat(balance(b)).isEqualTo(100);
        assertThat(transfers()).isEqualTo(1);
    }

    /** Hai cap tai khoan roi nhau nen khong cho nhau o buoc khoa: chi UNIQUE chan duoc. */
    @Test
    void br08_sameKeyOnDisjointAccounts_isStoppedByUniqueConstraintWith409() throws Exception {
        deposit(a, "d1", 500);
        deposit(a2, "d2", 500);

        MockHttpServletResponse second = whileHolding(
                () -> transferInCurrentTransaction("same", a, b, B, 100),
                () -> transfer("same", a2, C, 100));

        assertError(second, 409, "IDEMPOTENCY_KEY_REUSED");
        assertThat(balance(a)).isEqualTo(400);
        assertThat(balance(a2)).isEqualTo(500);
        assertThat(transfers()).isEqualTo(1);
    }

    /** Yeu cau dau chuyen het tien trong luc yeu cau gui lai cho khoa: phai tra ket qua cu. */
    @Test
    void br08_retryWaitingForLock_getsFirstResultEvenIfAccountIsEmptied() throws Exception {
        deposit(a, "d1", 500);

        MockHttpServletResponse retry = whileHolding(
                () -> transferInCurrentTransaction("t1", a, b, B, 500),
                () -> transfer("t1", a, B, 500));

        assertThat(retry.getStatus()).isEqualTo(201);
        assertThat(JsonPath.<Integer>read(retry.getContentAsString(), "$.balanceAfter")).isZero();
        assertThat(transfers()).isEqualTo(1);
    }

    /** Dieu kien phai xet tren du lieu SAU khi khoa, khong phai ban doc truoc do. */
    @ParameterizedTest
    @CsvSource({"true", "false"})
    void br02_br16_accountLockedByAdminWhileWaiting_returns409(boolean source) throws Exception {
        deposit(a, "d1", 500);

        MockHttpServletResponse response = whileHolding(
                () -> setStatus(source ? a : b, AccountStatus.LOCKED),
                () -> transfer("t1", a, B, 100));

        assertError(response, 409, "ACCOUNT_NOT_ACTIVE");
        assertUntouched(500);
    }

    @Test
    void br03_br16_balanceSpentWhileWaiting_returns409() throws Exception {
        deposit(a, "d1", 500);

        MockHttpServletResponse response = whileHolding(
                () -> transferInCurrentTransaction("t1", a, b, B, 500),
                () -> transfer("t2", a, C, 100));

        assertError(response, 409, "INSUFFICIENT_BALANCE");
        assertThat(balance(c)).isZero();
        assertThat(transfers()).isEqualTo(1);
    }

    private void transferInCurrentTransaction(String key, long from, long to, String toNumber, long amount) {
        transferExecutor.transfer(from, to, amount, null,
                IdempotentRequest.of(alice, key, TransactionType.TRANSFER, from, toNumber, amount, null));
        accountRepository.flush();
    }

    /** Chi co giao dich nap ban dau vao a, khong ghi them gi. */
    private void assertUntouched(long expectedBalance) {
        assertThat(balance(a)).isEqualTo(expectedBalance);
        assertThat(balance(b)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM account_transaction", Long.class)).isEqualTo(1);
    }

    private static void assertSuccessesAndErrors(List<MockHttpServletResponse> responses, int successes,
            String errorCode) throws Exception {
        for (MockHttpServletResponse response : responses) {
            if (response.getStatus() != 201) {
                assertError(response, 409, errorCode);
            }
        }
        assertThat(responses).filteredOn(response -> response.getStatus() == 201).hasSize(successes);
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

    private void deposit(long accountId, String key, long amount) throws Exception {
        assertThat(cash("deposits", accountId, key, amount).getStatus()).isEqualTo(201);
    }

    private MockHttpServletResponse cash(String operation, long accountId, String key, long amount)
            throws Exception {
        return perform(post("/accounts/" + accountId + "/" + operation), teller, key, "{\"amount\":" + amount + "}");
    }

    /** Alice chuyen tien. */
    private MockHttpServletResponse transfer(String key, long from, String to, long amount) throws Exception {
        return send(alice, key, body(from, to, String.valueOf(amount)));
    }

    private MockHttpServletResponse send(Long userId, String key, String body) throws Exception {
        return perform(post("/transfers"), userId, key, body);
    }

    private static String body(long from, String to, String amount) {
        return "{\"fromAccountId\":" + from + ",\"toAccountNumber\":\"" + to + "\",\"amount\":" + amount + "}";
    }

    private MockHttpServletResponse perform(MockHttpServletRequestBuilder request, Long userId, String key,
            String body) throws Exception {
        request.contentType(MediaType.APPLICATION_JSON).content(body);
        if (userId != null) {
            UserRole role = userId == teller ? UserRole.TELLER : UserRole.CUSTOMER;
            request.header("Authorization", "Bearer " + jwtService.issue(userId, role, false));
        }
        if (key != null) {
            request.header("Idempotency-Key", key);
        }
        return mockMvc.perform(request).andReturn().getResponse();
    }

    private String read(String url) throws Exception {
        MockHttpServletResponse response = mockMvc.perform(get(url).header("Authorization",
                "Bearer " + jwtService.issue(teller, UserRole.TELLER, false))).andReturn().getResponse();
        assertThat(response.getStatus()).isEqualTo(200);
        return response.getContentAsString();
    }

    private static void assertError(MockHttpServletResponse response, int status, String errorCode)
            throws Exception {
        assertThat(response.getContentAsString()).contains("\"" + errorCode + "\"");
        assertThat(response.getStatus()).isEqualTo(status);
    }

    private long customer(String idNumber, String email) {
        return jdbc.queryForObject("""
                INSERT INTO customer (full_name, date_of_birth, id_number, email, phone, created_at)
                VALUES ('Nguyen Van A', DATE '2000-01-01', ?, ?, '0900000001', now()) RETURNING id
                """, Long.class, idNumber, email);
    }

    private long user(String username, String role, Long customerId) {
        return jdbc.queryForObject("""
                INSERT INTO app_user (username, password_hash, role, customer_id, must_change_password)
                VALUES (?, 'x', ?, ?, false) RETURNING id
                """, Long.class, username, role, customerId);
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

    private long transfers() {
        return jdbc.queryForObject("SELECT count(*) FROM account_transaction WHERE type = 'TRANSFER'", Long.class);
    }
}
