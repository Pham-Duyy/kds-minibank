package com.kds.minibank;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import com.kds.minibank.TransferTest.MutableClock;
import com.kds.minibank.dto.ChangeStaffStatusRequest;
import com.kds.minibank.dto.ResetPasswordResponse;
import com.kds.minibank.entity.UserRole;
import com.kds.minibank.service.JwtService;
import com.kds.minibank.service.PasswordService;
import com.kds.minibank.service.StaffService;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** UC-15 toi UC-18 va BR-20, tu HTTP toi PostgreSQL that. */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, TransferTest.ClockConfiguration.class})
@ExtendWith(OutputCaptureExtension.class)
class StaffManagementTest {

    private static final Instant NOW = Instant.parse("2026-12-23T05:00:00Z");
    private static final String NEW_PASSWORD = "matkhau-moi-1";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    MutableClock clock;

    @Autowired
    JwtService jwtService;

    @Autowired
    JwtDecoder jwtDecoder;

    @Autowired
    StaffService staffService;

    @Autowired
    PasswordService passwordService;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Autowired
    TransactionTemplate transactions;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    PostgreSQLContainer postgres;

    long admin;

    @BeforeEach
    void setUp() {
        clock.now = NOW;
        admin = jdbc.queryForObject("""
                INSERT INTO app_user (username, password_hash, role, must_change_password)
                VALUES ('admin', ?, 'ADMIN', false) RETURNING id
                """, Long.class, passwordEncoder.encode("matkhau-admin-1"));
    }

    @AfterEach
    void cleanUp() {
        SecurityContextHolder.clearContext();
        for (String table : List.of("account_entry", "account_transaction", "account", "app_user", "customer")) {
            jdbc.update("DELETE FROM " + table);
        }
    }

    @Test
    void uc15_newTellerChangesPasswordThenServesCustomers() throws Exception {
        MockHttpServletResponse created = create("lan.nguyen", "  Nguyễn Thị Lan ");

        assertThat(created.getStatus()).isEqualTo(201);
        Map<String, Object> body = json(created, "$");
        assertThat(body).containsOnlyKeys("id", "username", "fullName", "status", "temporaryPassword",
                "temporaryPasswordExpiresAt").containsEntry("username", "lan.nguyen")
                .containsEntry("fullName", "Nguyễn Thị Lan").containsEntry("status", "ACTIVE")
                .containsEntry("temporaryPasswordExpiresAt", NOW.plus(Duration.ofHours(24)).toString());
        String temporary = (String) body.get("temporaryPassword");
        String token = token("lan.nguyen", temporary);
        assertError(customers(token), 403, "PASSWORD_CHANGE_REQUIRED");

        MockHttpServletResponse changed = change(token, temporary, NEW_PASSWORD);

        assertThat(customers(json(changed, "$.accessToken")).getStatus()).isEqualTo(200);
        assertError(send(get("/staff").header("Authorization", "Bearer " + json(changed, "$.accessToken"))),
                403, "ACCESS_DENIED");
    }

    @Test
    void br19_temporaryPasswordOfTeller_expiresAfter24Hours() throws Exception {
        String temporary = json(create("lan", "Lan"), "$.temporaryPassword");

        clock.now = NOW.plus(Duration.ofHours(24)).minusSeconds(1);
        assertThat(login("lan", temporary).getStatus()).isEqualTo(200);
        clock.now = NOW.plus(Duration.ofHours(24));
        assertError(login("lan", temporary), 401, "TEMP_PASSWORD_EXPIRED");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "ab", "Lan", "lan nguyen", "lân", "lan@example.com",
            "abcdefghijabcdefghijabcdefghijabcdefghijabcdefghijk"})
    void uc15_invalidUsername_isRejected(String username) throws Exception {
        assertError(create(username, "Lan"), 400, "VALIDATION_ERROR");
        assertThat(tellers()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"username\":\"lan\"}", "{\"username\":\"lan\",\"fullName\":\"  \"}",
            "{\"fullName\":\"Lan\"}"})
    void uc15_missingField_isRejected(String body) throws Exception {
        assertError(asAdmin(post("/staff").content(body)), 400, "VALIDATION_ERROR");
    }

    @Test
    void uc15_usernameAlreadyUsed_isRejected() throws Exception {
        create("lan", "Lan");

        assertError(create("lan", "Lan khac"), 409, "USERNAME_ALREADY_EXISTS");
        assertError(create("admin", "Gia mao"), 409, "USERNAME_ALREADY_EXISTS");
        assertThat(tellers()).isEqualTo(1);
    }

    /** Bam BCrypt nam giua buoc kiem tra va buoc ghi, nen ca hai deu qua buoc kiem tra. */
    @Test
    void uc15_twoRequestsWithTheSameUsername_onlyOneSucceeds() throws Exception {
        CyclicBarrier barrier = new CyclicBarrier(2);
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            for (int round = 0; round < 5; round++) {
                String username = "lan-" + round;
                List<Future<MockHttpServletResponse>> futures = List.of("Lan", "Hoa").stream()
                        .map(name -> executor.submit(() -> {
                            barrier.await(10, TimeUnit.SECONDS);
                            return create(username, name);
                        })).toList();
                MockHttpServletResponse first = futures.get(0).get(30, TimeUnit.SECONDS);
                MockHttpServletResponse second = futures.get(1).get(30, TimeUnit.SECONDS);

                boolean firstWon = first.getStatus() == 201;
                assertThat((firstWon ? first : second).getStatus()).isEqualTo(201);
                assertError(firstWon ? second : first, 409, "USERNAME_ALREADY_EXISTS");
            }
        }
        assertThat(tellers()).isEqualTo(5);
    }

    /** Chac chan di vao nhanh UNIQUE: ten da ghi nhung chua commit luc yeu cau sau kiem tra. */
    @Test
    void uc15_usernameTakenAfterTheCheck_isConflictNotServerError() throws Exception {
        try (ExecutorService executor = Executors.newSingleThreadExecutor()) {
            Future<MockHttpServletResponse>[] waiting = newFutures();
            transactions.executeWithoutResult(status -> {
                insertTeller("lan");
                waiting[0] = executor.submit(() -> create("lan", "Lan"));
                awaitBlockedSession();
            });

            assertError(waiting[0].get(30, TimeUnit.SECONDS), 409, "USERNAME_ALREADY_EXISTS");
        }
        assertThat(tellers()).isEqualTo(1);
    }

    @Test
    void uc16_listsOnlyTellersInOrderWithoutSecrets() throws Exception {
        long first = json(create("lan", "Lan"), "$.id", Number.class).longValue();
        long second = insertTeller("tu-bien-moi-truong");
        disable(first);

        MockHttpServletResponse response = asAdmin(get("/staff"));

        assertThat(response.getStatus()).isEqualTo(200);
        List<Map<String, Object>> items = json(response, "$.items");
        assertThat(items).hasSize(2);
        assertThat(items.get(0)).containsOnlyKeys("id", "username", "fullName", "status")
                .containsEntry("username", "lan").containsEntry("status", "DISABLED");
        assertThat(((Number) items.get(1).get("id")).longValue()).isEqualTo(second);
        assertThat(items.get(1)).containsEntry("fullName", null).containsEntry("status", "ACTIVE");
        MockHttpServletResponse page = asAdmin(get("/staff?page=1&size=1"));
        assertThat(JsonPath.<List<String>>read(page.getContentAsString(), "$.items[*].username"))
                .containsExactly("tu-bien-moi-truong");
        assertThat(json(page, "$.totalItems", Integer.class)).isEqualTo(2);
    }

    @ParameterizedTest
    @ValueSource(strings = {"page=-1", "size=0", "size=101", "size=abc"})
    void uc16_invalidPaging_isRejected(String query) throws Exception {
        assertError(asAdmin(get("/staff?" + query)), 400, "VALIDATION_ERROR");
    }

    @Test
    void br20_disabledTeller_losesAccessImmediatelyAndGetsItBack() throws Exception {
        long teller = insertTeller("lan");
        String token = token("lan", NEW_PASSWORD);
        assertThat(customers(token).getStatus()).isEqualTo(200);

        assertThat(json(changeStatus(teller, "DISABLED"), "$.status", String.class)).isEqualTo("DISABLED");

        assertError(customers(token), 401, "UNAUTHENTICATED");
        assertError(change(token, NEW_PASSWORD, "matkhau-moi-2"), 401, "UNAUTHENTICATED");
        assertError(login("lan", NEW_PASSWORD), 401, "STAFF_DISABLED");
        assertError(login("lan", "sai"), 401, "INVALID_CREDENTIALS");

        assertThat(json(changeStatus(teller, "ACTIVE"), "$.status", String.class)).isEqualTo("ACTIVE");

        assertThat(login("lan", NEW_PASSWORD).getStatus()).isEqualTo(200);
        assertThat(customers(token).getStatus()).isEqualTo(200);
    }

    /** Token cua nguoi con mat khau tam cung bi chan. */
    @Test
    void br20_disabledTellerWithTemporaryPassword_cannotChangeIt() throws Exception {
        MockHttpServletResponse created = create("lan", "Lan");
        String temporary = json(created, "$.temporaryPassword");
        String token = token("lan", temporary);
        disable(json(created, "$.id", Number.class).longValue());

        assertError(change(token, temporary, NEW_PASSWORD), 401, "UNAUTHENTICATED");
    }

    @Test
    void uc17_sameStatus_isConflict() throws Exception {
        long teller = insertTeller("lan");

        assertError(changeStatus(teller, "ACTIVE"), 409, "INVALID_STATUS_TRANSITION");
        disable(teller);
        assertError(changeStatus(teller, "DISABLED"), 409, "INVALID_STATUS_TRANSITION");
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"status\":null}", "{\"status\":\"LOCKED\"}", "{\"status\":1}",
            "{\"status\":\"disabled\"}"})
    void uc17_invalidStatus_isRejected(String body) throws Exception {
        long teller = insertTeller("lan");

        assertError(asAdmin(patch("/staff/" + teller).content(body)), 400, "VALIDATION_ERROR");
        assertThat(stored(teller)).containsEntry("status", "ACTIVE");
    }

    /** ADMIN va khach hang khong phai la doi tuong quan ly; ADMIN cung khong tu khoa duoc minh. */
    @Test
    void uc17_uc18_onlyApplyToTellers() throws Exception {
        long customer = customerLogin();
        for (long id : List.of(admin, customer, admin + 1_000_000)) {
            Object before = id > admin + 1000 ? null : stored(id);
            assertError(changeStatus(id, "DISABLED"), 404, "STAFF_NOT_FOUND");
            assertError(asAdmin(post("/staff/" + id + "/reset-password")), 404, "STAFF_NOT_FOUND");
            if (before != null) {
                assertThat(stored(id)).isEqualTo(before);
            }
        }
    }

    /** Lop bao ve cuoi cung khi sua truc tiep trong database. */
    @Test
    void br20_databaseRefusesToDisableAdmin() {
        assertThatThrownBy(() -> jdbc.update("UPDATE app_user SET status = 'DISABLED' WHERE id = ?", admin))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void uc18_resetReplacesPasswordButDoesNotEnable() throws Exception {
        long teller = insertTeller("lan");
        disable(teller);

        MockHttpServletResponse reset = asAdmin(post("/staff/" + teller + "/reset-password"));

        assertThat(reset.getStatus()).isEqualTo(200);
        assertThat(json(reset, "$.username", String.class)).isEqualTo("lan");
        assertThat(json(reset, "$.temporaryPasswordExpiresAt", String.class))
                .isEqualTo(NOW.plus(Duration.ofHours(24)).toString());
        String temporary = json(reset, "$.temporaryPassword");
        assertError(login("lan", temporary), 401, "STAFF_DISABLED");
        changeStatus(teller, "ACTIVE");
        assertError(login("lan", NEW_PASSWORD), 401, "INVALID_CREDENTIALS");
        assertThat(json(login("lan", temporary), "$.mustChangePassword", Boolean.class)).isTrue();
    }

    /** Khong khoa ban ghi thi yeu cau sau ghi lai moi cot voi gia tri cu va lam mat trang thai DISABLED. */
    @Test
    void br20_passwordChangeWaitingForDisable_keepsTheDisabledStatus() throws Exception {
        long teller = insertTeller("lan");
        try (ExecutorService executor = Executors.newSingleThreadExecutor()) {
            Future<MockHttpServletResponse>[] waiting = newFutures();
            String token = token("lan", NEW_PASSWORD);
            asService(() -> transactions.executeWithoutResult(status -> {
                staffService.changeStatus(teller, new ChangeStaffStatusRequest("DISABLED"));
                waiting[0] = executor.submit(() -> change(token, NEW_PASSWORD, "matkhau-moi-2"));
                awaitBlockedSession();
            }));
            waiting[0].get(30, TimeUnit.SECONDS);
        }

        assertThat(stored(teller)).containsEntry("status", "DISABLED");
        assertError(login("lan", "matkhau-moi-2"), 401, "STAFF_DISABLED");
    }

    @Test
    void uc17_disableWaitingForReset_keepsTheTemporaryPassword() throws Exception {
        long teller = insertTeller("lan");
        ResetPasswordResponse[] reset = new ResetPasswordResponse[1];
        try (ExecutorService executor = Executors.newSingleThreadExecutor()) {
            Future<MockHttpServletResponse>[] waiting = newFutures();
            asService(() -> transactions.executeWithoutResult(status -> {
                reset[0] = passwordService.resetStaff(teller);
                waiting[0] = executor.submit(() -> changeStatus(teller, "DISABLED"));
                awaitBlockedSession();
            }));
            assertThat(waiting[0].get(30, TimeUnit.SECONDS).getStatus()).isEqualTo(200);
        }

        assertError(login("lan", reset[0].temporaryPassword()), 401, "STAFF_DISABLED");
        assertError(login("lan", NEW_PASSWORD), 401, "INVALID_CREDENTIALS");
    }

    @Test
    void actionsAreLoggedByIdWithoutPasswords(CapturedOutput output) throws Exception {
        MockHttpServletResponse created = create("lan", "Lan");
        long teller = json(created, "$.id", Number.class).longValue();
        MockHttpServletResponse reset = asAdmin(post("/staff/" + teller + "/reset-password"));
        disable(teller);

        assertThat(output.getAll())
                .contains("ADMIN " + admin + " tao nhan vien " + teller)
                .contains("ADMIN " + admin + " cap lai mat khau nhan vien " + teller)
                .contains("ADMIN " + admin + " doi trang thai nhan vien " + teller + " thanh DISABLED")
                .doesNotContain(json(created, "$.temporaryPassword", String.class))
                .doesNotContain(json(reset, "$.temporaryPassword", String.class));
    }

    /** Nang cap tu ban 1.1.0: nguoi dung cu deu ACTIVE va giu nguyen mat khau. */
    @Test
    void migrationKeepsExistingUsersActive() {
        jdbc.execute("CREATE DATABASE nang_cap");
        String url = postgres.getJdbcUrl().replaceFirst("/" + postgres.getDatabaseName(), "/nang_cap");
        DriverManagerDataSource old =
                new DriverManagerDataSource(url, postgres.getUsername(), postgres.getPassword());
        Flyway.configure().dataSource(old).target("5").load().migrate();
        JdbcTemplate oldJdbc = new JdbcTemplate(old);
        oldJdbc.update("INSERT INTO app_user (username, password_hash, role, must_change_password) "
                + "VALUES ('admin', 'bam-1', 'ADMIN', false), ('teller', 'bam-2', 'TELLER', true)");

        Flyway.configure().dataSource(old).load().migrate();

        assertThat(oldJdbc.queryForList(
                "SELECT username, password_hash, must_change_password, full_name, status FROM app_user ORDER BY id"))
                .extracting(row -> row.values().toString())
                .containsExactly("[admin, bam-1, false, null, ACTIVE]", "[teller, bam-2, true, null, ACTIVE]");
    }

    /** Goi thang Service trong luong cua test, voi ADMIN la nguoi goi. */
    private void asService(Runnable action) {
        SecurityContextHolder.getContext().setAuthentication(
                new JwtAuthenticationToken(jwtDecoder.decode(adminToken())));
        action.run();
    }

    @SuppressWarnings("unchecked")
    private static Future<MockHttpServletResponse>[] newFutures() {
        return new Future[1];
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

    private int tellers() {
        return jdbc.queryForObject("SELECT count(*) FROM app_user WHERE role = 'TELLER'", Integer.class);
    }

    private Map<String, Object> stored(long id) {
        return jdbc.queryForMap("SELECT * FROM app_user WHERE id = ?", id);
    }

    /** Giao dich vien da doi mat khau; full_name de trong nhu tai khoan tao tu bien moi truong. */
    private long insertTeller(String username) {
        return jdbc.queryForObject("""
                INSERT INTO app_user (username, password_hash, role, must_change_password)
                VALUES (?, ?, 'TELLER', false) RETURNING id
                """, Long.class, username, passwordEncoder.encode(NEW_PASSWORD));
    }

    private long customerLogin() {
        long customer = jdbc.queryForObject("""
                INSERT INTO customer (full_name, date_of_birth, id_number, email, phone, created_at)
                VALUES ('An', DATE '2000-01-01', '001200000001', 'an@example.com', '0900000001', now()) RETURNING id
                """, Long.class);
        return jdbc.queryForObject("""
                INSERT INTO app_user (username, password_hash, role, customer_id, must_change_password)
                VALUES ('an@example.com', 'x', 'CUSTOMER', ?, false) RETURNING id
                """, Long.class, customer);
    }

    private void disable(long id) throws Exception {
        assertThat(changeStatus(id, "DISABLED").getStatus()).isEqualTo(200);
    }

    private MockHttpServletResponse changeStatus(long id, String status) throws Exception {
        return asAdmin(patch("/staff/" + id).content("{\"status\":\"" + status + "\"}"));
    }

    private MockHttpServletResponse create(String username, String fullName) throws Exception {
        return asAdmin(post("/staff")
                .content("{\"username\":\"" + username + "\",\"fullName\":\"" + fullName + "\"}"));
    }

    private MockHttpServletResponse customers(String token) throws Exception {
        return send(get("/customers").header("Authorization", "Bearer " + token));
    }

    private MockHttpServletResponse change(String token, String current, String next) throws Exception {
        return send(post("/auth/change-password").header("Authorization", "Bearer " + token)
                .content("{\"currentPassword\":\"" + current + "\",\"newPassword\":\"" + next + "\"}"));
    }

    private String token(String username, String password) throws Exception {
        return json(login(username, password), "$.accessToken");
    }

    private MockHttpServletResponse login(String username, String password) throws Exception {
        return send(post("/auth/login")
                .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"));
    }

    private String adminToken() {
        return jwtService.issue(admin, UserRole.ADMIN, false);
    }

    private MockHttpServletResponse asAdmin(MockHttpServletRequestBuilder request) throws Exception {
        return send(request.header("Authorization", "Bearer " + adminToken()));
    }

    private MockHttpServletResponse send(MockHttpServletRequestBuilder request) throws Exception {
        MockHttpServletResponse response =
                mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON)).andReturn().getResponse();
        response.setCharacterEncoding("UTF-8");
        return response;
    }

    private static <T> T json(MockHttpServletResponse response, String path) throws Exception {
        return JsonPath.read(response.getContentAsString(), path);
    }

    private static <T> T json(MockHttpServletResponse response, String path, Class<T> type) throws Exception {
        return type.cast(JsonPath.read(response.getContentAsString(), path));
    }

    private static void assertError(MockHttpServletResponse response, int status, String errorCode)
            throws Exception {
        assertThat(json(response, "$.errorCode", String.class)).isEqualTo(errorCode);
        assertThat(response.getStatus()).isEqualTo(status);
    }
}
