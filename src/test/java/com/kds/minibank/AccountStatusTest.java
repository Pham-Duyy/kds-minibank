package com.kds.minibank;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import com.kds.minibank.entity.UserRole;
import com.kds.minibank.service.JwtService;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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
import org.junit.jupiter.params.provider.MethodSource;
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

/** UC-11, UC-12 tu HTTP toi PostgreSQL that. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AccountStatusTest {

    private static final String A = "9000000001";
    private static final String B = "9000000002";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtService jwtService;

    @Autowired
    TransactionTemplate transactions;

    @Autowired
    JdbcTemplate jdbc;

    long admin;
    long teller;
    long alice;
    long aliceCustomer;
    /** a cua Alice, b cua khach khac. */
    long a;
    long b;
    int keys;

    @BeforeEach
    void setUp() {
        admin = user("admin-1", UserRole.ADMIN, null);
        teller = user("teller-1", UserRole.TELLER, null);
        aliceCustomer = customer("001200000001", "alice@example.com");
        alice = user("alice@example.com", UserRole.CUSTOMER, aliceCustomer);
        a = account(aliceCustomer, A);
        b = account(customer("001200000002", "bob@example.com"), B);
    }

    /** BR-17 duoc kiem tra sau MOI test, roi moi don du lieu. */
    @AfterEach
    void br17_ledgerMatchesBalances_thenCleanUp() {
        try {
            assertThat(jdbc.queryForList("""
                    SELECT a.id FROM account a
                    WHERE a.balance <> (SELECT COALESCE(SUM(e.amount), 0) FROM account_entry e WHERE e.account_id = a.id)
                       OR (a.status = 'CLOSED' AND a.balance <> 0)
                    """, Long.class)).as("tai khoan lech so cai, hoac da dong ma con tien").isEmpty();
        } finally {
            for (String table : List.of("account_status_log", "account_entry", "account_transaction",
                    "account", "app_user", "customer")) {
                jdbc.update("DELETE FROM " + table);
            }
        }
    }

    @Test
    void lockUnlockAndClose_followTheWholeLifeOfAnAccount() throws Exception {
        assertThat(cash("deposits", a, 500).getStatus()).isEqualTo(201);

        MockHttpServletResponse locked = change(a, "LOCKED", " Khach bao mat giay to ");
        assertThat(locked.getStatus()).isEqualTo(200);
        assertThat(JsonPath.<Map<String, Object>>read(locked.getContentAsString(), "$"))
                .containsOnlyKeys("id", "accountNumber", "customerId", "balance", "status", "createdAt")
                .containsEntry("status", "LOCKED").containsEntry("balance", 500);
        assertError(transfer(200), 409, "ACCOUNT_NOT_ACTIVE");
        assertError(cash("deposits", a, 1), 409, "ACCOUNT_NOT_ACTIVE");
        assertError(cash("withdrawals", a, 1), 409, "ACCOUNT_NOT_ACTIVE");
        assertError(change(a, "CLOSED", "x"), 409, "ACCOUNT_BALANCE_NOT_ZERO");

        assertThat(change(a, "ACTIVE", "Da xac minh").getStatus()).isEqualTo(200);
        assertThat(transfer(200).getStatus()).isEqualTo(201);
        assertError(change(a, "CLOSED", "x"), 409, "ACCOUNT_BALANCE_NOT_ZERO");
        assertThat(cash("withdrawals", a, 300).getStatus()).isEqualTo(201);
        assertThat(change(a, "CLOSED", "Khach yeu cau").getStatus()).isEqualTo(200);

        assertThat(jdbc.queryForList("""
                SELECT old_status || '>' || new_status || ':' || reason || ':' || (changed_by = ?)
                    || ':' || (changed_at > now() - interval '1 minute')
                FROM account_status_log WHERE account_id = ? ORDER BY id
                """, String.class, admin, a)).containsExactly(
                "ACTIVE>LOCKED:Khach bao mat giay to:true:true",
                "LOCKED>ACTIVE:Da xac minh:true:true",
                "ACTIVE>CLOSED:Khach yeu cau:true:true");
    }

    @Test
    void lockedEmptyAccount_canBeClosedAndNeverReopened() throws Exception {
        assertThat(change(a, "LOCKED", "x").getStatus()).isEqualTo(200);
        assertThat(change(a, "CLOSED", "x").getStatus()).isEqualTo(200);

        for (String status : List.of("ACTIVE", "LOCKED", "CLOSED")) {
            assertError(change(a, status, "x"), 409, "INVALID_STATUS_TRANSITION");
        }
        assertThat(status(a)).isEqualTo("CLOSED");
        assertThat(logCount()).isEqualTo(2);
    }

    /** Gui lai yeu cau khoa: khong ghi nhat ky lan hai. */
    @Test
    void repeatedLock_isRejectedWithoutSecondLog() throws Exception {
        assertThat(change(a, "LOCKED", "x").getStatus()).isEqualTo(200);
        assertError(change(a, "LOCKED", "x"), 409, "INVALID_STATUS_TRANSITION");

        assertThat(logCount()).isEqualTo(1);
    }

    @Test
    void br12_closingFreesASlotButLockingDoesNot() throws Exception {
        account(aliceCustomer, "9000000003");
        account(aliceCustomer, "9000000004");
        assertThat(change(a, "LOCKED", "x").getStatus()).isEqualTo(200);
        assertError(open(), 409, "ACCOUNT_LIMIT_REACHED");

        assertThat(change(a, "CLOSED", "x").getStatus()).isEqualTo(200);
        assertThat(open().getStatus()).isEqualTo(201);
    }

    static List<String> invalidBodies() {
        return List.of("{}", "{\"status\":\"LOCKED\"}", "{\"reason\":\"x\"}",
                "{\"status\":2,\"reason\":\"x\"}", "{\"status\":\"2\",\"reason\":\"x\"}",
                "{\"status\":\"closed\",\"reason\":\"x\"}", "{\"status\":\"\",\"reason\":\"x\"}",
                "{\"status\":null,\"reason\":\"x\"}", "{\"status\":\"CLOSED\",\"reason\":\"\"}",
                "{\"status\":\"CLOSED\",\"reason\":\"   \"}",
                "{\"status\":\"CLOSED\",\"reason\":\"" + "x".repeat(256) + "\"}");
    }

    @ParameterizedTest
    @MethodSource("invalidBodies")
    void invalidBody_returns400AndChangesNothing(String body) throws Exception {
        assertError(change(admin, UserRole.ADMIN, a, body), 400, "VALIDATION_ERROR");

        assertThat(status(a)).isEqualTo("ACTIVE");
        assertThat(logCount()).isZero();
    }

    @Test
    void reasonOf255Characters_isAccepted() throws Exception {
        assertThat(change(a, "LOCKED", "ệ".repeat(255)).getStatus()).isEqualTo(200);
    }

    @Test
    void onlyAdminCanChangeStatus_andUnknownAccountIsNotFound() throws Exception {
        String body = "{\"status\":\"LOCKED\",\"reason\":\"x\"}";
        assertError(change(teller, UserRole.TELLER, a, body), 403, "ACCESS_DENIED");
        assertError(change(alice, UserRole.CUSTOMER, a, body), 403, "ACCESS_DENIED");
        assertError(change(b + 1000, "LOCKED", "x"), 404, "ACCOUNT_NOT_FOUND");

        assertThat(status(a)).isEqualTo("ACTIVE");
        assertThat(logCount()).isZero();
    }

    /** Vi du lost update o SRS muc 5.6: admin khoa trong luc mot giao dich dang doi so du. */
    @Test
    void lockWaitingForTransaction_keepsTheNewBalance() throws Exception {
        MockHttpServletResponse response = changeWhileDepositIsOpen("LOCKED");

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(JsonPath.<Integer>read(response.getContentAsString(), "$.balance")).isEqualTo(700);
        assertThat(status(a)).isEqualTo("LOCKED");
        assertThat(balance(a)).isEqualTo(700);
    }

    /** BR-14 phai xet tren so du da khoa, neu khong se co tai khoan da dong ma con tien. */
    @Test
    void br14_closeWaitingForDeposit_isRejected() throws Exception {
        assertError(changeWhileDepositIsOpen("CLOSED"), 409, "ACCOUNT_BALANCE_NOT_ZERO");

        assertThat(status(a)).isEqualTo("ACTIVE");
        assertThat(logCount()).isZero();
    }

    @Test
    void twoAdminsLockingAtOnce_onlyOneSucceeds() throws Exception {
        List<MockHttpServletResponse> responses =
                together(List.of(() -> change(a, "LOCKED", "x"), () -> change(a, "LOCKED", "x")));

        assertThat(responses).extracting(MockHttpServletResponse::getStatus).containsExactlyInAnyOrder(200, 409);
        assertThat(logCount()).isEqualTo(1);
    }

    @Test
    void depositsRacingWithLock_neverLoseMoney() throws Exception {
        List<Callable<MockHttpServletResponse>> calls = new ArrayList<>();
        calls.add(() -> change(a, "LOCKED", "x"));
        for (int i = 0; i < 7; i++) {
            String key = "race-" + i;
            calls.add(() -> cash("deposits", a, 100, key));
        }

        List<MockHttpServletResponse> responses = together(calls);

        assertThat(responses.getFirst().getStatus()).isEqualTo(200);
        List<MockHttpServletResponse> deposits = responses.subList(1, responses.size());
        assertThat(deposits).allMatch(r -> r.getStatus() == 201 || r.getStatus() == 409);
        assertThat(balance(a)).isEqualTo(100 * deposits.stream().filter(r -> r.getStatus() == 201).count());
        assertThat(status(a)).isEqualTo("LOCKED");
    }

    /** Mot lan nap 700 dang giu khoa ban ghi a; admin goi API va phai cho toi khi no commit. */
    private MockHttpServletResponse changeWhileDepositIsOpen(String status) throws Exception {
        try (ExecutorService executor = Executors.newSingleThreadExecutor()) {
            Future<MockHttpServletResponse> change = transactions.execute(tx -> {
                jdbc.update("UPDATE account SET balance = balance + 700, version = version + 1 WHERE id = ?", a);
                long id = jdbc.queryForObject("""
                        INSERT INTO account_transaction
                            (type, to_account_id, amount, created_by, idempotency_key, request_hash, created_at)
                        VALUES ('DEPOSIT', ?, 700, ?, 'open', repeat('0', 64), now()) RETURNING id
                        """, Long.class, a, teller);
                jdbc.update("""
                        INSERT INTO account_entry (transaction_id, account_id, amount, balance_after, created_at)
                        VALUES (?, ?, 700, 700, now())
                        """, id, a);
                Future<MockHttpServletResponse> waiting = executor.submit(() -> change(a, status, "x"));
                awaitBlockedSession();
                return waiting;
            });
            return change.get(30, TimeUnit.SECONDS);
        }
    }

    /** Cho toi khi co mot ket noi khac dang doi khoa trong PostgreSQL. */
    private void awaitBlockedSession() {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
        while (jdbc.queryForObject("SELECT count(*) FROM pg_stat_activity WHERE wait_event_type = 'Lock'",
                Integer.class) == 0) {
            assertThat(System.nanoTime()).as("khong co yeu cau nao phai cho khoa").isLessThan(deadline);
            try {
                Thread.sleep(20);
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    private static List<MockHttpServletResponse> together(List<Callable<MockHttpServletResponse>> calls)
            throws Exception {
        CyclicBarrier barrier = new CyclicBarrier(calls.size());
        try (ExecutorService executor = Executors.newFixedThreadPool(calls.size())) {
            List<Future<MockHttpServletResponse>> futures = calls.stream().map(call -> executor.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return call.call();
            })).toList();
            List<MockHttpServletResponse> responses = new ArrayList<>();
            for (Future<MockHttpServletResponse> future : futures) {
                responses.add(future.get(30, TimeUnit.SECONDS));
            }
            return responses;
        }
    }

    private MockHttpServletResponse change(long accountId, String status, String reason) throws Exception {
        return change(admin, UserRole.ADMIN, accountId,
                "{\"status\":\"" + status + "\",\"reason\":\"" + reason + "\"}");
    }

    private MockHttpServletResponse change(long userId, UserRole role, long accountId, String body)
            throws Exception {
        return send(patch("/accounts/" + accountId), userId, role, body);
    }

    private MockHttpServletResponse open() throws Exception {
        return send(post("/accounts"), teller, UserRole.TELLER, "{\"customerId\":" + aliceCustomer + "}");
    }

    private MockHttpServletResponse cash(String operation, long accountId, long amount) throws Exception {
        return cash(operation, accountId, amount, "k" + keys++);
    }

    private MockHttpServletResponse cash(String operation, long accountId, long amount, String key)
            throws Exception {
        return send(post("/accounts/" + accountId + "/" + operation).header("Idempotency-Key", key),
                teller, UserRole.TELLER, "{\"amount\":" + amount + "}");
    }

    private MockHttpServletResponse transfer(long amount) throws Exception {
        return send(post("/transfers").header("Idempotency-Key", "k" + keys++), alice, UserRole.CUSTOMER,
                "{\"fromAccountId\":" + a + ",\"toAccountNumber\":\"" + B + "\",\"amount\":" + amount + "}");
    }

    private MockHttpServletResponse send(MockHttpServletRequestBuilder request, long userId, UserRole role,
            String body) throws Exception {
        return mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(body)
                .header("Authorization", "Bearer " + jwtService.issue(userId, role, false)))
                .andReturn().getResponse();
    }

    private static void assertError(MockHttpServletResponse response, int status, String errorCode)
            throws Exception {
        assertThat(response.getContentAsString()).contains("\"" + errorCode + "\"");
        assertThat(response.getStatus()).isEqualTo(status);
    }

    private String status(long accountId) {
        return jdbc.queryForObject("SELECT status FROM account WHERE id = ?", String.class, accountId);
    }

    private long balance(long accountId) {
        return jdbc.queryForObject("SELECT balance FROM account WHERE id = ?", Long.class, accountId);
    }

    private int logCount() {
        return jdbc.queryForObject("SELECT count(*) FROM account_status_log", Integer.class);
    }

    private long customer(String idNumber, String email) {
        return jdbc.queryForObject("""
                INSERT INTO customer (full_name, date_of_birth, id_number, email, phone, created_at)
                VALUES ('Nguyen Van A', DATE '2000-01-01', ?, ?, '0900000001', now()) RETURNING id
                """, Long.class, idNumber, email);
    }

    private long user(String username, UserRole role, Long customerId) {
        return jdbc.queryForObject("""
                INSERT INTO app_user (username, password_hash, role, customer_id, must_change_password)
                VALUES (?, 'x', ?, ?, false) RETURNING id
                """, Long.class, username, role.name(), customerId);
    }

    private long account(long customer, String number) {
        return jdbc.queryForObject("""
                INSERT INTO account (account_number, customer_id, balance, status, version, created_at)
                VALUES (?, ?, 0, 'ACTIVE', 0, now()) RETURNING id
                """, Long.class, number, customer);
    }
}
