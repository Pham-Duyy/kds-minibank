package com.kds.minibank;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import com.kds.minibank.TransferTest.MutableClock;
import com.kds.minibank.entity.UserRole;
import com.kds.minibank.service.JwtService;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/** UC-20 (so lieu tong quan) va UC-21 (nhat ky tai khoan), tu HTTP toi PostgreSQL that. Moi test tu rollback. */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, TransferTest.ClockConfiguration.class})
@Transactional
class OverviewTest {

    /** 12:00 ngay 25/12/2026 gio Viet Nam. */
    private static final Instant NOON = Instant.parse("2026-12-25T05:00:00Z");

    @Autowired
    MockMvc mockMvc;

    @Autowired
    MutableClock clock;

    @Autowired
    JwtService jwtService;

    @Autowired
    JdbcTemplate jdbc;

    long admin;
    long customerUser;
    long a;
    long b;
    int keys;

    @BeforeEach
    void setUp() {
        clock.now = NOON;
        admin = user("admin-1", "ADMIN", null);
        long customer = jdbc.queryForObject("""
                INSERT INTO customer (full_name, date_of_birth, id_number, email, phone, created_at)
                VALUES ('Nguyễn Văn An', DATE '2000-01-01', '001200000001', 'an@example.com', '0900000001', now())
                RETURNING id
                """, Long.class);
        customerUser = user("an@example.com", "CUSTOMER", customer);
        a = account(customer, "9000000001");
        b = account(customer, "9000000002");
    }

    // ---------- UC-20 ----------

    /** Di qua API that: chuyen tien co hai but toan nhung chi la mot giao dich, va tong so du khop so cai (BR-17). */
    @Test
    void uc20_countsEachTransactionOnce_andBalanceMatchesLedger() throws Exception {
        order("/accounts/" + a + "/deposits", admin, UserRole.ADMIN, "{\"amount\":1000}");
        order("/accounts/" + b + "/deposits", admin, UserRole.ADMIN, "{\"amount\":50}");
        order("/accounts/" + a + "/withdrawals", admin, UserRole.ADMIN, "{\"amount\":200}");
        order("/transfers", customerUser, UserRole.CUSTOMER,
                "{\"fromAccountId\":" + a + ",\"toAccountNumber\":\"9000000002\",\"amount\":300}");

        String body = overview("");

        assertThat(today(body)).isEqualTo(Map.of("date", "2026-12-25", "deposits", total(2, 1050),
                "withdrawals", total(1, 200), "transfers", total(1, 300)));
        assertThat(JsonPath.<Integer>read(body, "$.totalBalance")).isEqualTo(850)
                .isEqualTo(jdbc.queryForObject("SELECT SUM(amount) FROM account_entry", Integer.class));
        assertThat(JsonPath.<Integer>read(body, "$.customerCount")).isEqualTo(1);
    }

    @Test
    void uc20_accountsByStatus_lockedBalanceIsStillCounted() throws Exception {
        jdbc.update("UPDATE account SET balance = 700, status = 'LOCKED' WHERE id = ?", a);

        String body = overview("");

        assertThat(JsonPath.<Map<String, Object>>read(body, "$.accounts"))
                .isEqualTo(Map.of("active", 1, "locked", 1, "closed", 0));
        assertThat(JsonPath.<Integer>read(body, "$.totalBalance")).isEqualTo(700);
    }

    @Test
    void br18_dayBoundariesFollowVietnamTime() throws Exception {
        deposit(1, "2026-12-18T16:59:59.999999Z");
        deposit(2, "2026-12-18T17:00:00Z");
        deposit(4, "2026-12-24T16:59:59.999999Z");
        deposit(8, "2026-12-24T17:00:00Z");
        deposit(16, "2026-12-25T16:59:59.999999Z");
        deposit(32, "2026-12-25T17:00:00Z");

        String body = overview("?days=7");

        assertThat(JsonPath.<List<String>>read(body, "$.daily[*].date")).containsExactly("2026-12-19", "2026-12-20",
                "2026-12-21", "2026-12-22", "2026-12-23", "2026-12-24", "2026-12-25");
        assertThat(JsonPath.<List<Integer>>read(body, "$.daily[*].deposits.amount"))
                .containsExactly(2, 0, 0, 0, 0, 4, 24);
    }

    /** 23:59 roi 00:00 gio Viet Nam: "hom nay" doi ngay, du UTC van la ngay cu. */
    @Test
    void br18_todayChangesAtVietnamMidnight() throws Exception {
        clock.now = Instant.parse("2026-12-31T16:59:59Z");
        assertThat(today(overview(""))).containsEntry("date", "2026-12-31");
        clock.now = Instant.parse("2026-12-31T17:00:00Z");
        assertThat(today(overview(""))).containsEntry("date", "2027-01-01");
    }

    @Test
    void uc20_thirtyDays_everyDayIsPresentEvenWithoutTransactions() throws Exception {
        String body = overview("?days=30");

        List<String> expected = LocalDate.parse("2026-11-26").datesUntil(LocalDate.parse("2026-12-26"))
                .map(LocalDate::toString).toList();
        assertThat(JsonPath.<List<String>>read(body, "$.daily[*].date")).hasSize(30).isEqualTo(expected);
        assertThat(JsonPath.<List<Integer>>read(body, "$.daily[*].transfers.count")).containsOnly(0);
    }

    @Test
    void uc20_emptySystem_isAllZero() throws Exception {
        jdbc.update("DELETE FROM account");

        String body = overview("");

        assertThat(JsonPath.<Integer>read(body, "$.totalBalance")).isZero();
        assertThat(JsonPath.<Map<String, Object>>read(body, "$.accounts"))
                .isEqualTo(Map.of("active", 0, "locked", 0, "closed", 0));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-7", "8", "31", "365", "07", "7.0", "abc"})
    void uc20_onlySevenOrThirtyDays(String days) throws Exception {
        assertError(send(get("/reports/overview").param("days", days)), 400, "VALIDATION_ERROR");
    }

    // ---------- UC-21 ----------

    @Test
    void uc21_lockAndUnlock_appearNewestFirstWithWhoAndWhy() throws Exception {
        changeStatus("LOCKED", "Nghi ngờ gian lận");
        clock.now = NOON.plusSeconds(60);
        changeStatus("ACTIVE", "Đã xác minh");

        MockHttpServletResponse response = send(get("/account-status-logs"));

        List<Map<String, Object>> items = JsonPath.read(response.getContentAsString(), "$.items");
        assertThat(items).hasSize(2);
        assertThat(items.get(1)).containsOnlyKeys("id", "changedAt", "accountId", "accountNumber", "customerName",
                        "oldStatus", "newStatus", "reason", "changedBy")
                .containsEntry("changedAt", NOON.toString()).containsEntry("accountId", (int) a)
                .containsEntry("accountNumber", "9000000001").containsEntry("customerName", "Nguyễn Văn An")
                .containsEntry("oldStatus", "ACTIVE").containsEntry("newStatus", "LOCKED")
                .containsEntry("reason", "Nghi ngờ gian lận").containsEntry("changedBy", "admin-1");
        assertThat(items.get(0)).containsEntry("newStatus", "ACTIVE").containsEntry("reason", "Đã xác minh");
    }

    @Test
    void br18_logMonthBoundariesFollowVietnamTime() throws Exception {
        long novemberLast = log("2026-11-30T16:59:59.999999Z");
        long decemberFirst = log("2026-11-30T17:00:00Z");
        long decemberLast = log("2026-12-31T16:59:59.999999Z");
        long januaryFirst = log("2026-12-31T17:00:00Z");

        assertThat(logIds("?month=2026-11")).containsExactly(novemberLast);
        assertThat(logIds("?month=2026-12")).containsExactly(decemberLast, decemberFirst);
        assertThat(logIds("?month=2027-01")).containsExactly(januaryFirst);
        assertThat(logIds("?month=2099-01")).isEmpty();
        assertThat(logIds("")).hasSize(4);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "&month=2026-12"})
    void uc21_pages_haveNoGapOrDuplicate(String month) throws Exception {
        List<Long> newestFirst = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            newestFirst.addFirst(log(NOON.toString()));
        }

        List<Long> paged = new ArrayList<>();
        for (int page = 0; page < 3; page++) {
            paged.addAll(logIds("?size=2&page=" + page + month));
        }

        assertThat(paged).isEqualTo(newestFirst);
        assertThat(logIds("?size=2&page=3" + month)).isEmpty();
        String body = send(get("/account-status-logs?size=2" + month)).getContentAsString();
        assertThat(JsonPath.<Integer>read(body, "$.totalItems")).isEqualTo(5);
        assertThat(JsonPath.<Integer>read(body, "$.totalPages")).isEqualTo(3);
    }

    @ParameterizedTest
    @ValueSource(strings = {"month=abc", "month=2026-13", "month=2026-1", "page=-1", "size=0", "size=101", "page=x"})
    void uc21_invalidQueryIsRejected(String query) throws Exception {
        assertError(send(get("/account-status-logs?" + query)), 400, "VALIDATION_ERROR");
    }

    private String overview(String query) throws Exception {
        MockHttpServletResponse response = send(get("/reports/overview" + query));
        assertThat(response.getStatus()).isEqualTo(200);
        return response.getContentAsString();
    }

    private static Map<String, Object> today(String body) {
        return JsonPath.read(body, "$.daily[-1]");
    }

    private static Map<String, Object> total(int count, int amount) {
        return Map.of("count", count, "amount", amount);
    }

    private List<Long> logIds(String query) throws Exception {
        MockHttpServletResponse response = send(get("/account-status-logs" + query));
        assertThat(response.getStatus()).isEqualTo(200);
        return JsonPath.<List<Number>>read(response.getContentAsString(), "$.items[*].id").stream()
                .map(Number::longValue).toList();
    }

    private void order(String path, long userId, UserRole role, String body) throws Exception {
        MockHttpServletResponse response = mockMvc.perform(post(path).contentType(MediaType.APPLICATION_JSON)
                .content(body).header("Idempotency-Key", "k-" + keys++)
                .header("Authorization", "Bearer " + jwtService.issue(userId, role, false))).andReturn().getResponse();
        assertThat(response.getStatus()).isEqualTo(201);
    }

    private void changeStatus(String status, String reason) throws Exception {
        MockHttpServletResponse response = send(patch("/accounts/" + a).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"" + status + "\",\"reason\":\"" + reason + "\"}"));
        assertThat(response.getStatus()).isEqualTo(200);
    }

    private MockHttpServletResponse send(MockHttpServletRequestBuilder request) throws Exception {
        MockHttpServletResponse response = mockMvc.perform(request
                .header("Authorization", "Bearer " + jwtService.issue(admin, UserRole.ADMIN, false)))
                .andReturn().getResponse();
        response.setCharacterEncoding("UTF-8");
        return response;
    }

    private static void assertError(MockHttpServletResponse response, int status, String code) throws Exception {
        assertThat(response.getStatus()).isEqualTo(status);
        assertThat(JsonPath.<String>read(response.getContentAsString(), "$.errorCode")).isEqualTo(code);
    }

    private void deposit(long amount, String createdAt) {
        jdbc.update("""
                INSERT INTO account_transaction (type, to_account_id, amount, created_by, idempotency_key,
                    request_hash, created_at)
                VALUES ('DEPOSIT', ?, ?, ?, ?, repeat('0', 64), ?)
                """, a, amount, admin, "sql-" + keys++, Instant.parse(createdAt).atOffset(ZoneOffset.UTC));
    }

    private long log(String changedAt) {
        return jdbc.queryForObject("""
                INSERT INTO account_status_log (account_id, old_status, new_status, reason, changed_by, changed_at)
                VALUES (?, 'ACTIVE', 'LOCKED', 'x', ?, ?) RETURNING id
                """, Long.class, a, admin, Instant.parse(changedAt).atOffset(ZoneOffset.UTC));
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
}
