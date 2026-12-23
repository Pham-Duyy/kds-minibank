package com.kds.minibank;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import com.kds.minibank.TransferTest.MutableClock;
import com.kds.minibank.dto.ResetPasswordResponse;
import com.kds.minibank.entity.UserRole;
import com.kds.minibank.service.JwtService;
import com.kds.minibank.service.PasswordService;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

/** UC-13, UC-14 tu HTTP toi PostgreSQL that. */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, TransferTest.ClockConfiguration.class})
class PasswordTest {

    private static final Instant NOW = Instant.parse("2026-12-23T05:00:00Z");
    private static final String EMAIL = "an@example.com";
    private static final String NEW_PASSWORD = "matkhau-moi-1";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    MutableClock clock;

    @Autowired
    JwtService jwtService;

    @Autowired
    PasswordService passwordService;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Autowired
    TransactionTemplate transactions;

    @Autowired
    JdbcTemplate jdbc;

    long teller;
    long customer;
    String temporaryPassword;

    /** Khach vua dang ky tai quay, con mat khau tam. */
    @BeforeEach
    void setUp() throws Exception {
        clock.now = NOW;
        teller = staff("teller-1", UserRole.TELLER, "x", false);
        MockHttpServletResponse registered = send(post("/customers")
                .header("Authorization", bearer(tellerToken())).content("""
                {"fullName":"Nguyen Van A","dateOfBirth":"2000-01-01","idNumber":"001200000001",
                 "email":"an@example.com","phone":"0900000001"}"""));
        assertThat(registered.getStatus()).isEqualTo(201);
        customer = JsonPath.<Number>read(registered.getContentAsString(), "$.id").longValue();
        temporaryPassword = JsonPath.read(registered.getContentAsString(), "$.temporaryPassword");
    }

    @AfterEach
    void cleanUp() {
        for (String table : List.of("account_entry", "account_transaction", "account", "app_user", "customer")) {
            jdbc.update("DELETE FROM " + table);
        }
    }

    @Test
    void uc13_customerReplacesTemporaryPasswordAndCanUseTheApi() throws Exception {
        long account = JsonPath.<Number>read(send(post("/accounts").header("Authorization", bearer(tellerToken()))
                .content("{\"customerId\":" + customer + "}")).getContentAsString(), "$.id").longValue();
        String oldToken = token(EMAIL, temporaryPassword);
        assertError(account(oldToken, account), 403, "PASSWORD_CHANGE_REQUIRED");

        MockHttpServletResponse changed = change(oldToken, temporaryPassword, NEW_PASSWORD);

        assertThat(changed.getStatus()).isEqualTo(200);
        Map<String, Object> body = JsonPath.read(changed.getContentAsString(), "$");
        assertThat(body).containsOnlyKeys("accessToken");
        assertThat(account((String) body.get("accessToken"), account).getStatus()).isEqualTo(200);
        // Token cu van con co, chi goi duoc doi mat khau
        assertError(account(oldToken, account), 403, "PASSWORD_CHANGE_REQUIRED");
        assertError(change(oldToken, "sai", "matkhau-moi-2"), 400, "WRONG_CURRENT_PASSWORD");

        assertError(login(EMAIL, temporaryPassword), 401, "INVALID_CREDENTIALS");
        // Mat khau tu dat khong co han
        clock.now = NOW.plus(Duration.ofDays(30));
        MockHttpServletResponse login = login(EMAIL, NEW_PASSWORD);
        assertThat(login.getStatus()).isEqualTo(200);
        assertThat(JsonPath.<Boolean>read(login.getContentAsString(), "$.mustChangePassword")).isFalse();
    }

    @Test
    void uc13_initialAdminCanStartWorking() throws Exception {
        staff("admin-1", UserRole.ADMIN, "admin-pass-1", true);
        clock.now = NOW.plus(Duration.ofDays(30));

        String token = JsonPath.read(change(token("admin-1", "admin-pass-1"), "admin-pass-1", NEW_PASSWORD)
                .getContentAsString(), "$.accessToken");

        assertThat(send(get("/customers").header("Authorization", bearer(token))).getStatus()).isEqualTo(200);
    }

    /** Dang nhap khi mat khau tam con han, nhung toi luc doi thi da het han. */
    @Test
    void br19_validTokenDoesNotExtendTheTemporaryPassword() throws Exception {
        clock.now = NOW.plus(Duration.ofHours(24)).minusSeconds(1);
        String token = token(EMAIL, temporaryPassword);
        Map<String, Object> before = storedPassword();

        clock.now = NOW.plus(Duration.ofHours(24));
        assertError(change(token, temporaryPassword, NEW_PASSWORD), 401, "TEMP_PASSWORD_EXPIRED");
        assertThat(storedPassword()).isEqualTo(before);
    }

    @Test
    void uc13_rejectedChange_leavesPasswordUntouched() throws Exception {
        String token = token(EMAIL, temporaryPassword);
        Map<String, Object> before = storedPassword();

        assertError(change(token, "sai", NEW_PASSWORD), 400, "WRONG_CURRENT_PASSWORD");
        assertError(change(token, temporaryPassword, "yeu"), 400, "WEAK_PASSWORD");
        assertError(change(token, temporaryPassword, temporaryPassword), 400, "WEAK_PASSWORD");
        assertError(change(token, temporaryPassword, "a1" + "x".repeat(71)), 400, "WEAK_PASSWORD");

        assertThat(storedPassword()).isEqualTo(before);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"currentPassword\":\"a\"}", "{\"newPassword\":\"abcdefg1\"}",
            "{\"currentPassword\":\" \",\"newPassword\":\"abcdefg1\"}"})
    void uc13_missingField_returns400(String body) throws Exception {
        assertError(send(post("/auth/change-password")
                .header("Authorization", bearer(token(EMAIL, temporaryPassword))).content(body)),
                400, "VALIDATION_ERROR");
    }

    @Test
    void uc13_needsAToken() throws Exception {
        assertError(send(post("/auth/change-password").content("{}")), 401, "UNAUTHENTICATED");
    }

    @Test
    void uc14_expiredTemporaryPassword_isReplacedForAnother24Hours() throws Exception {
        clock.now = NOW.plus(Duration.ofHours(30));
        assertError(login(EMAIL, temporaryPassword), 401, "TEMP_PASSWORD_EXPIRED");

        MockHttpServletResponse response = reset(tellerToken(), customer);

        assertThat(response.getStatus()).isEqualTo(200);
        Map<String, Object> body = JsonPath.read(response.getContentAsString(), "$");
        assertThat(body).containsOnlyKeys("username", "temporaryPassword", "temporaryPasswordExpiresAt")
                .containsEntry("username", EMAIL)
                .containsEntry("temporaryPasswordExpiresAt", clock.now.plus(Duration.ofHours(24)).toString());
        String next = (String) body.get("temporaryPassword");
        assertError(login(EMAIL, temporaryPassword), 401, "INVALID_CREDENTIALS");
        clock.now = NOW.plus(Duration.ofHours(54)).minusSeconds(1);
        assertThat(change(token(EMAIL, next), next, NEW_PASSWORD).getStatus()).isEqualTo(200);
    }

    @Test
    void uc14_forgottenPassword_isReplacedAndMustBeChanged() throws Exception {
        assertThat(change(token(EMAIL, temporaryPassword), temporaryPassword, NEW_PASSWORD).getStatus())
                .isEqualTo(200);

        String next = JsonPath.read(reset(tellerToken(), customer).getContentAsString(), "$.temporaryPassword");

        assertError(login(EMAIL, NEW_PASSWORD), 401, "INVALID_CREDENTIALS");
        assertThat(JsonPath.<Boolean>read(login(EMAIL, next).getContentAsString(), "$.mustChangePassword"))
                .isTrue();
    }

    @Test
    void uc14_unknownCustomerOrCustomerCaller_isRejected() throws Exception {
        assertError(reset(tellerToken(), customer + 1000), 404, "CUSTOMER_NOT_FOUND");
        long user = jdbc.queryForObject("SELECT id FROM app_user WHERE username = ?", Long.class, EMAIL);
        assertError(reset(jwtService.issue(user, UserRole.CUSTOMER, false), customer), 403, "ACCESS_DENIED");
    }

    /** Nguoi biet mat khau cu khong duoc ghi de len mat khau tam vua cap. */
    @Test
    void changeWaitingForReset_failsAndKeepsTheNewTemporaryPassword() throws Exception {
        String token = token(EMAIL, temporaryPassword);
        try (ExecutorService executor = Executors.newSingleThreadExecutor()) {
            Future<MockHttpServletResponse>[] change = new Future[1];
            ResetPasswordResponse reset = transactions.execute(status -> {
                ResetPasswordResponse response = passwordService.reset(customer);
                change[0] = executor.submit(() -> change(token, temporaryPassword, NEW_PASSWORD));
                awaitBlockedSession();
                return response;
            });

            assertError(change[0].get(30, TimeUnit.SECONDS), 400, "WRONG_CURRENT_PASSWORD");
            assertThat(login(EMAIL, reset.temporaryPassword()).getStatus()).isEqualTo(200);
            assertError(login(EMAIL, NEW_PASSWORD), 401, "INVALID_CREDENTIALS");
        }
    }

    @Test
    void twoChangesFromTheSamePassword_onlyOneSucceeds() throws Exception {
        String token = token(EMAIL, temporaryPassword);
        CyclicBarrier barrier = new CyclicBarrier(2);
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            List<Future<MockHttpServletResponse>> futures = List.of("matkhau-moi-1", "matkhau-moi-2").stream()
                    .map(next -> executor.submit(() -> {
                        barrier.await(10, TimeUnit.SECONDS);
                        return change(token, temporaryPassword, next);
                    })).toList();
            MockHttpServletResponse first = futures.get(0).get(30, TimeUnit.SECONDS);
            MockHttpServletResponse second = futures.get(1).get(30, TimeUnit.SECONDS);

            boolean firstWon = first.getStatus() == 200;
            assertThat((firstWon ? first : second).getStatus()).isEqualTo(200);
            assertError(firstWon ? second : first, 400, "WRONG_CURRENT_PASSWORD");
            assertThat(login(EMAIL, firstWon ? "matkhau-moi-1" : "matkhau-moi-2").getStatus()).isEqualTo(200);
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

    private Map<String, Object> storedPassword() {
        return jdbc.queryForMap("""
                SELECT password_hash, must_change_password, temp_password_expires_at
                FROM app_user WHERE username = ?""", EMAIL);
    }

    private String tellerToken() {
        return jwtService.issue(teller, UserRole.TELLER, false);
    }

    private MockHttpServletResponse change(String token, String current, String next) throws Exception {
        return send(post("/auth/change-password").header("Authorization", bearer(token))
                .content("{\"currentPassword\":\"" + current + "\",\"newPassword\":\"" + next + "\"}"));
    }

    private MockHttpServletResponse reset(String token, long customerId) throws Exception {
        return send(post("/customers/" + customerId + "/reset-password").header("Authorization", bearer(token)));
    }

    private MockHttpServletResponse account(String token, long account) throws Exception {
        return send(get("/accounts/" + account).header("Authorization", bearer(token)));
    }

    private String token(String username, String password) throws Exception {
        return JsonPath.read(login(username, password).getContentAsString(), "$.accessToken");
    }

    private MockHttpServletResponse login(String username, String password) throws Exception {
        return send(post("/auth/login")
                .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"));
    }

    private MockHttpServletResponse send(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON)).andReturn().getResponse();
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    private static void assertError(MockHttpServletResponse response, int status, String errorCode)
            throws Exception {
        assertThat(JsonPath.<String>read(response.getContentAsString(), "$.errorCode")).isEqualTo(errorCode);
        assertThat(response.getStatus()).isEqualTo(status);
    }

    private long staff(String username, UserRole role, String password, boolean mustChangePassword) {
        return jdbc.queryForObject("""
                INSERT INTO app_user (username, password_hash, role, must_change_password)
                VALUES (?, ?, ?, ?) RETURNING id
                """, Long.class, username, passwordEncoder.encode(password), role.name(), mustChangePassword);
    }
}
