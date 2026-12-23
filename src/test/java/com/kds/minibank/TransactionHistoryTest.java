package com.kds.minibank;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.kds.minibank.entity.UserRole;
import com.kds.minibank.service.JwtService;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** UC-09, UC-10 tu HTTP toi PostgreSQL that. Moi test tu rollback. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class TransactionHistoryTest {

    private static final String NOON = "2026-12-10T05:00:00Z";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtService jwtService;

    @Autowired
    JdbcTemplate jdbc;

    long teller;
    long account;
    long otherAccount;
    int keys;

    @BeforeEach
    void setUp() {
        teller = jdbc.queryForObject("""
                INSERT INTO app_user (username, password_hash, role, must_change_password)
                VALUES ('teller-1', 'x', 'TELLER', false) RETURNING id
                """, Long.class);
        long customer = jdbc.queryForObject("""
                INSERT INTO customer (full_name, date_of_birth, id_number, email, phone, created_at)
                VALUES ('Nguyen Van A', DATE '2000-01-01', '001200000001', 'a@example.com', '0900000001', now())
                RETURNING id
                """, Long.class);
        account = account(customer, "9000000001");
        otherAccount = account(customer, "9000000002");
    }

    /** Di qua API nap, rut that de chac chan doc dung du lieu LedgerWriter da ghi. */
    @Test
    void depositAndWithdrawal_appearInHistoryAndDetail() throws Exception {
        long deposit = cash("deposits", "{\"amount\":500,\"description\":\"Nop tien\"}");
        long withdrawal = cash("withdrawals", "{\"amount\":200}");

        mockMvc.perform(get("/accounts/" + account + "/transactions").header("Authorization", token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(2))
                .andExpect(jsonPath("$.items[0].transactionId").value(withdrawal))
                .andExpect(jsonPath("$.items[0].type").value("WITHDRAWAL"))
                .andExpect(jsonPath("$.items[0].amount").value(-200))
                .andExpect(jsonPath("$.items[0].balanceAfter").value(300))
                .andExpect(jsonPath("$.items[1].transactionId").value(deposit))
                .andExpect(jsonPath("$.items[1].type").value("DEPOSIT"))
                .andExpect(jsonPath("$.items[1].amount").value(500))
                .andExpect(jsonPath("$.items[1].description").value("Nop tien"))
                .andExpect(jsonPath("$.items[1].balanceAfter").value(500))
                .andExpect(jsonPath("$.items[1].createdAt").isNotEmpty());

        mockMvc.perform(get("/transactions/" + deposit).header("Authorization", token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactionId").value(deposit))
                .andExpect(jsonPath("$.type").value("DEPOSIT"))
                .andExpect(jsonPath("$.amount").value(500))
                .andExpect(jsonPath("$.from").isEmpty())
                .andExpect(jsonPath("$.to.accountNumber").value("9000000001"))
                .andExpect(jsonPath("$.to.balanceAfter").value(500));
        mockMvc.perform(get("/transactions/" + withdrawal).header("Authorization", token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("WITHDRAWAL"))
                .andExpect(jsonPath("$.amount").value(200))
                .andExpect(jsonPath("$.from.accountNumber").value("9000000001"))
                .andExpect(jsonPath("$.from.balanceAfter").value(300))
                .andExpect(jsonPath("$.to").isEmpty());
    }

    /** UC-08 chua co nen ghi thang giao dich chuyen tien vao database. */
    @Test
    void transfer_showsBothSidesInDetailAndOwnSideInHistory() throws Exception {
        long transfer = transaction("TRANSFER", account, otherAccount, 100, NOON);
        entry(transfer, account, -100, 400, NOON);
        entry(transfer, otherAccount, 100, 700, NOON);

        mockMvc.perform(get("/transactions/" + transfer).header("Authorization", token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("TRANSFER"))
                .andExpect(jsonPath("$.amount").value(100))
                .andExpect(jsonPath("$.from.accountNumber").value("9000000001"))
                .andExpect(jsonPath("$.from.balanceAfter").value(400))
                .andExpect(jsonPath("$.to.accountNumber").value("9000000002"))
                .andExpect(jsonPath("$.to.balanceAfter").value(700))
                .andExpect(jsonPath("$.createdAt").value(NOON));

        String own = history(account, "");
        assertThat(JsonPath.<List<Integer>>read(own, "$.items[*].amount")).containsExactly(-100);
        assertThat(JsonPath.<List<Integer>>read(own, "$.items[*].balanceAfter")).containsExactly(400);
        assertThat(JsonPath.<List<Integer>>read(history(otherAccount, ""), "$.items[*].balanceAfter"))
                .containsExactly(700);
    }

    @Test
    void br18_monthBoundariesFollowVietnamTime() throws Exception {
        long novemberLast = deposit("2026-11-30T16:59:59.999999Z");
        long decemberFirst = deposit("2026-11-30T17:00:00Z");
        long decemberLast = deposit("2026-12-31T16:59:59.999999Z");
        long januaryFirst = deposit("2026-12-31T17:00:00Z");

        assertThat(ids(history(account, "?month=2026-11"))).containsExactly(novemberLast);
        assertThat(ids(history(account, "?month=2026-12"))).containsExactly(decemberLast, decemberFirst);
        assertThat(ids(history(account, "?month=2027-01"))).containsExactly(januaryFirst);
        assertThat(ids(history(account, ""))).hasSize(4);
    }

    @ParameterizedTest
    @ValueSource(strings = {"2099-01", "0000-01", "9999-12"})
    void monthWithoutTransactions_returnsEmptyList(String month) throws Exception {
        deposit(NOON);

        String body = history(account, "?month=" + month);

        assertThat(ids(body)).isEmpty();
        assertThat(JsonPath.<Integer>read(body, "$.totalItems")).isZero();
    }

    @Test
    void order_isByIdDescending_notByTime() throws Exception {
        long first = deposit(NOON);
        long sameTime = deposit(NOON);
        long earlierTime = deposit("2026-12-09T05:00:00Z");

        assertThat(ids(history(account, ""))).containsExactly(earlierTime, sameTime, first);
        assertThat(ids(history(account, "?month=2026-12"))).containsExactly(earlierTime, sameTime, first);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "&month=2026-12"})
    void pages_haveNoGapOrDuplicate(String month) throws Exception {
        List<Long> newestFirst = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            newestFirst.addFirst(deposit(NOON));
        }

        List<Long> paged = new ArrayList<>();
        for (int page = 0; page < 3; page++) {
            String body = history(account, "?size=2&page=" + page + month);
            assertThat(JsonPath.<Integer>read(body, "$.totalItems")).isEqualTo(5);
            assertThat(JsonPath.<Integer>read(body, "$.totalPages")).isEqualTo(3);
            paged.addAll(ids(body));
        }

        assertThat(paged).isEqualTo(newestFirst);
        assertThat(ids(history(account, "?size=2&page=3" + month))).isEmpty();
        assertThat(ids(history(account, "?size=100" + month))).isEqualTo(newestFirst);
    }

    @ParameterizedTest
    @ValueSource(strings = {"LOCKED", "CLOSED"})
    void inactiveAccount_historyIsStillReadable(String accountStatus) throws Exception {
        long id = deposit(NOON);
        jdbc.update("UPDATE account SET status = ? WHERE id = ?", accountStatus, account);

        assertThat(ids(history(account, ""))).containsExactly(id);
    }

    @Test
    void accountWithoutTransactions_returnsEmptyList_unknownAccountReturns404() throws Exception {
        deposit(NOON);

        assertThat(ids(history(otherAccount, ""))).isEmpty();
        mockMvc.perform(get("/accounts/" + (otherAccount + 1000) + "/transactions").header("Authorization", token()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("ACCOUNT_NOT_FOUND"));
    }

    @Test
    void unknownTransaction_returns404() throws Exception {
        mockMvc.perform(get("/transactions/" + (deposit(NOON) + 1000)).header("Authorization", token()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("TRANSACTION_NOT_FOUND"));
    }

    private String token() {
        return "Bearer " + jwtService.issue(teller, UserRole.TELLER, false);
    }

    private String history(long accountId, String query) throws Exception {
        return mockMvc.perform(get("/accounts/" + accountId + "/transactions" + query).header("Authorization", token()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private static List<Long> ids(String body) {
        return JsonPath.<List<Number>>read(body, "$.items[*].transactionId").stream().map(Number::longValue).toList();
    }

    private long cash(String operation, String body) throws Exception {
        String response = mockMvc.perform(post("/accounts/" + account + "/" + operation)
                        .header("Authorization", token()).header("Idempotency-Key", "api-" + keys++)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.<Number>read(response, "$.transactionId").longValue();
    }

    private long deposit(String createdAt) {
        long id = transaction("DEPOSIT", null, account, 10, createdAt);
        entry(id, account, 10, 10, createdAt);
        return id;
    }

    private long transaction(String type, Long from, Long to, long amount, String createdAt) {
        return jdbc.queryForObject("""
                INSERT INTO account_transaction (type, from_account_id, to_account_id, amount, created_by,
                    idempotency_key, request_hash, created_at)
                VALUES (?, ?, ?, ?, ?, ?, repeat('0', 64), ?) RETURNING id
                """, Long.class, type, from, to, amount, teller, "sql-" + keys++, time(createdAt));
    }

    private void entry(long transactionId, long accountId, long amount, long balanceAfter, String createdAt) {
        jdbc.update("""
                INSERT INTO account_entry (transaction_id, account_id, amount, balance_after, created_at)
                VALUES (?, ?, ?, ?, ?)
                """, transactionId, accountId, amount, balanceAfter, time(createdAt));
    }

    private static Object time(String instant) {
        return Instant.parse(instant).atOffset(ZoneOffset.UTC);
    }

    private long account(long customer, String number) {
        return jdbc.queryForObject("""
                INSERT INTO account (account_number, customer_id, balance, status, version, created_at)
                VALUES (?, ?, 0, 'ACTIVE', 0, now()) RETURNING id
                """, Long.class, number, customer);
    }
}
