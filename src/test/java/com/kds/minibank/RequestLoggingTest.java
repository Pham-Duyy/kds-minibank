package com.kds.minibank;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import com.kds.minibank.config.JwtProperties;
import com.kds.minibank.entity.UserRole;
import com.kds.minibank.service.JwtService;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Doc log that in ra khi goi API qua Security Filter that. Dung profile dev vi no in nhieu nhat. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@ExtendWith(OutputCaptureExtension.class)
@Import(TestcontainersConfiguration.class)
class RequestLoggingTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtService jwtService;

    @Autowired
    JwtProperties jwtProperties;

    @Autowired
    JdbcTemplate jdbc;

    long teller;
    long alice;
    long bob;
    long account;

    @BeforeEach
    void setUp() {
        teller = user("teller-1", UserRole.TELLER, null);
        long aliceCustomer = customer("001200000001", "alice@example.com");
        alice = user("alice@example.com", UserRole.CUSTOMER, aliceCustomer);
        bob = user("bob@example.com", UserRole.CUSTOMER, customer("001200000002", "bob@example.com"));
        account = jdbc.queryForObject("""
                INSERT INTO account (account_number, customer_id, balance, status, version, created_at)
                VALUES ('9000000001', ?, 0, 'ACTIVE', 0, now()) RETURNING id
                """, Long.class, aliceCustomer);
    }

    @AfterEach
    void cleanUp() {
        for (String table : List.of("account_entry", "account_transaction", "account", "app_user", "customer")) {
            jdbc.update("DELETE FROM " + table);
        }
    }

    @Test
    void success_logsTimeCallerApiStatusAndDuration(CapturedOutput output) throws Exception {
        send(as(alice, UserRole.CUSTOMER, get("/accounts/" + account)), 200);

        assertThat(requestLines(output)).singleElement().asString().matches(
                "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}\\.\\d{3}Z +INFO .*RequestLoggingFilter +: "
                        + "user=" + alice + " GET /accounts/" + account + " status=200 time=\\d+ms");
    }

    @Test
    void unauthenticatedRequests_areLoggedAsAnonymous(CapturedOutput output) throws Exception {
        send(get("/customers"), 401);
        send(get("/customers").header("Authorization", "Bearer abc"), 401);
        send(post("/auth/login").content("{\"username\":\"go-nham-mat-khau\",\"password\":\"sai\"}"), 401);

        assertThat(messages(output)).containsExactly(
                "user=anonymous GET /customers status=401",
                "user=anonymous GET /customers status=401",
                "user=anonymous POST /auth/login status=401");
        // Nguoi dung hay go nham mat khau vao o ten dang nhap
        assertThat(output.getAll()).doesNotContain("go-nham-mat-khau");
    }

    @Test
    void forbiddenRequests_keepTheCaller(CapturedOutput output) throws Exception {
        send(as(alice, UserRole.CUSTOMER, get("/customers")), 403);
        send(get("/accounts/" + account).header("Authorization",
                "Bearer " + jwtService.issue(alice, UserRole.CUSTOMER, true)), 403);
        send(as(bob, UserRole.CUSTOMER, get("/accounts/" + account)), 403);

        assertThat(messages(output)).containsExactly(
                "user=" + alice + " GET /customers status=403",
                "user=" + alice + " GET /accounts/" + account + " status=403",
                "user=" + bob + " GET /accounts/" + account + " status=403");
    }

    @Test
    void businessErrors_logTheirStatusOnce(CapturedOutput output) throws Exception {
        send(as(teller, UserRole.TELLER, get("/accounts/999999999")), 404);
        send(as(teller, UserRole.TELLER, get("/khong-co")), 404);
        send(as(teller, UserRole.TELLER, get("/accounts/abc")), 400);
        send(as(teller, UserRole.TELLER, post("/accounts/" + account + "/withdrawals")
                .header("Idempotency-Key", "k1").content("{\"amount\":1}")), 409);

        assertThat(messages(output)).containsExactly(
                "user=" + teller + " GET /accounts/999999999 status=404",
                "user=" + teller + " GET /khong-co status=404",
                "user=" + teller + " GET /accounts/abc status=400",
                "user=" + teller + " POST /accounts/" + account + "/withdrawals status=409");
    }

    /** Cung mot luong xu ly: nguoi goi truoc khong duoc dinh sang request sau. */
    @Test
    void callersAreNotMixedUp(CapturedOutput output) throws Exception {
        send(as(alice, UserRole.CUSTOMER, get("/accounts/" + account)), 200);
        send(get("/accounts/" + account), 401);
        send(as(teller, UserRole.TELLER, get("/accounts/" + account)), 200);

        assertThat(messages(output)).extracting(line -> line.substring(0, line.indexOf(' ')))
                .containsExactly("user=" + alice, "user=anonymous", "user=" + teller);
    }

    @Test
    void queryString_isNotLogged(CapturedOutput output) throws Exception {
        send(as(teller, UserRole.TELLER, get("/customers?name=TenKhachHang&page=0")), 200);

        assertThat(messages(output)).containsExactly("user=" + teller + " GET /customers status=200");
        assertThat(output.getAll()).doesNotContain("TenKhachHang");
    }

    /** Di het cac API co mat khau va token, roi tim trong TOAN BO log. */
    @Test
    void passwordsAndTokens_neverAppearAnywhereInTheLog(CapturedOutput output) throws Exception {
        List<String> secrets = new ArrayList<>(List.of("matkhau-moi-1", "matkhau-sai-1", jwtProperties.secret()));
        String tellerToken = jwtService.issue(teller, UserRole.TELLER, false);
        secrets.add(tellerToken);

        String registered = send(post("/customers").header("Authorization", "Bearer " + tellerToken).content("""
                {"fullName":"Nguyen Van C","dateOfBirth":"2000-01-01","idNumber":"001200000003",
                 "email":"c@example.com","phone":"0900000003"}"""), 201);
        String temporary = JsonPath.read(registered, "$.temporaryPassword");
        long customer = JsonPath.<Number>read(registered, "$.id").longValue();
        secrets.add(temporary);
        send(login("c@example.com", "matkhau-sai-1"), 401);
        String token = JsonPath.read(send(login("c@example.com", temporary), 200), "$.accessToken");
        secrets.add(token);
        send(change(token, "matkhau-sai-1", "matkhau-moi-1"), 400);
        secrets.add(JsonPath.read(send(change(token, temporary, "matkhau-moi-1"), 200), "$.accessToken"));
        secrets.add(jdbc.queryForObject("SELECT password_hash FROM app_user WHERE username = 'c@example.com'",
                String.class));
        secrets.add(JsonPath.read(send(post("/customers/" + customer + "/reset-password")
                .header("Authorization", "Bearer " + tellerToken), 200), "$.temporaryPassword"));

        assertThat(messages(output)).hasSize(6);
        // Chac chan dang chay voi log chi tiet cua dev, neu khong phep thu nay qua de
        assertThat(output.getAll()).contains("org.hibernate.SQL").contains("insert into app_user");
        for (String secret : secrets) {
            assertThat(output.getAll().contains(secret)).as("log co chua mat khau hoac token").isFalse();
        }
        assertThat(output.getAll()).doesNotContain("Bearer");
    }

    private static MockHttpServletRequestBuilder login(String username, String password) {
        return post("/auth/login")
                .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}");
    }

    private static MockHttpServletRequestBuilder change(String token, String current, String next) {
        return post("/auth/change-password").header("Authorization", "Bearer " + token)
                .content("{\"currentPassword\":\"" + current + "\",\"newPassword\":\"" + next + "\"}");
    }

    private MockHttpServletRequestBuilder as(long userId, UserRole role, MockHttpServletRequestBuilder request) {
        return request.header("Authorization", "Bearer " + jwtService.issue(userId, role, false));
    }

    private String send(MockHttpServletRequestBuilder request, int expectedStatus) throws Exception {
        MockHttpServletResponse response =
                mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON)).andReturn().getResponse();
        assertThat(response.getStatus()).isEqualTo(expectedStatus);
        return response.getContentAsString();
    }

    /** Bo dong "Filter ... configured for use" cua Spring luc khoi dong, chi co o muc DEBUG. */
    private static List<String> requestLines(CapturedOutput output) {
        return output.getAll().lines()
                .filter(line -> line.contains("RequestLoggingFilter") && line.contains("user=")).toList();
    }

    /** Phan sau ten logger, bo thoi gian xu ly. */
    private static List<String> messages(CapturedOutput output) {
        return requestLines(output).stream()
                .map(line -> line.substring(line.indexOf("user=")).replaceFirst(" time=\\d+ms$", "")).toList();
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
}
