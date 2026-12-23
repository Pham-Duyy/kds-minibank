package com.kds.minibank;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import com.kds.minibank.TransferTest.MutableClock;
import com.kds.minibank.entity.UserRole;
import com.kds.minibank.service.JwtService;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import javax.crypto.spec.SecretKeySpec;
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
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** UC-01 va viec kiem tra JWT, tu HTTP toi PostgreSQL that. */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, TransferTest.ClockConfiguration.class})
class LoginTest {

    private static final Instant NOW = Instant.parse("2026-12-23T05:00:00Z");

    @Autowired
    MockMvc mockMvc;

    @Autowired
    MutableClock clock;

    @Autowired
    JwtService jwtService;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Autowired
    JdbcTemplate jdbc;

    long teller;

    @BeforeEach
    void setUp() {
        clock.now = NOW;
        teller = jdbc.queryForObject("""
                INSERT INTO app_user (username, password_hash, role, must_change_password)
                VALUES ('Teller-1', ?, 'TELLER', false) RETURNING id
                """, Long.class, passwordEncoder.encode("mat-khau-1"));
    }

    @AfterEach
    void cleanUp() {
        for (String table : List.of("account_entry", "account_transaction", "account", "app_user", "customer")) {
            jdbc.update("DELETE FROM " + table);
        }
    }

    @Test
    void validLogin_returnsUsableTokenAndNothingElse() throws Exception {
        MockHttpServletResponse response = login("Teller-1", "mat-khau-1");

        assertThat(response.getStatus()).isEqualTo(200);
        String json = response.getContentAsString();
        assertThat(JsonPath.<java.util.Map<String, Object>>read(json, "$"))
                .containsOnlyKeys("accessToken", "role", "mustChangePassword")
                .containsEntry("role", "TELLER").containsEntry("mustChangePassword", false);
        assertThat(customers(JsonPath.read(json, "$.accessToken")).getStatus()).isEqualTo(200);
    }

    @Test
    void wrongUsernameOrPassword_return401WithSameMessage() throws Exception {
        MockHttpServletResponse wrongPassword = login("Teller-1", "sai");
        MockHttpServletResponse unknown = login("khong-co", "mat-khau-1");
        // Username nhan vien phan biet hoa thuong
        MockHttpServletResponse wrongCase = login("teller-1", "mat-khau-1");

        for (MockHttpServletResponse response : List.of(wrongPassword, unknown, wrongCase)) {
            assertError(response, 401, "INVALID_CREDENTIALS");
            assertThat(message(response)).isEqualTo(message(wrongPassword));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"username\":\"a\"}", "{\"password\":\"a\"}",
            "{\"username\":\" \",\"password\":\"a\"}", "{\"username\":\"a\",\"password\":\"\"}"})
    void missingField_returns400(String body) throws Exception {
        assertError(send(post("/auth/login").content(body)), 400, "VALIDATION_ERROR");
    }

    /** Client con giu token cu trong header van phai dang nhap lai duoc. */
    @Test
    void loginIgnoresExpiredOrInvalidToken() throws Exception {
        String old = jwtService.issue(teller, UserRole.TELLER, false);
        clock.now = NOW.plus(Duration.ofHours(1));

        for (String token : List.of(old, "abc")) {
            assertThat(send(post("/auth/login").header("Authorization", "Bearer " + token)
                    .content(loginBody("Teller-1", "mat-khau-1"))).getStatus()).isEqualTo(200);
        }
    }

    /** Tu dang ky tai quay, dang nhap bang mat khau tam, toi khi mat khau tam het han. */
    @Test
    void br19_temporaryPassword_worksFor24HoursAndOnlyAllowsChangingPassword() throws Exception {
        String registered = send(post("/customers")
                .header("Authorization", "Bearer " + jwtService.issue(teller, UserRole.TELLER, false)).content("""
                {"fullName":"Nguyen Van A","dateOfBirth":"2000-01-01","idNumber":"001200000001",
                 "email":"an@example.com","phone":"0900000001"}""")).getContentAsString();
        String password = JsonPath.read(registered, "$.temporaryPassword");

        clock.now = NOW.plus(Duration.ofHours(24)).minusSeconds(1);
        MockHttpServletResponse response = login("An@Example.com", password);
        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(JsonPath.<Boolean>read(response.getContentAsString(), "$.mustChangePassword")).isTrue();
        assertThat(response.getContentAsString()).doesNotContain(password);
        String token = JsonPath.read(response.getContentAsString(), "$.accessToken");
        assertError(send(get("/accounts/1").header("Authorization", "Bearer " + token)),
                403, "PASSWORD_CHANGE_REQUIRED");

        clock.now = NOW.plus(Duration.ofHours(24));
        assertError(login("an@example.com", password), 401, "TEMP_PASSWORD_EXPIRED");
        assertError(login("an@example.com", "sai"), 401, "INVALID_CREDENTIALS");
    }

    @Test
    void tokenIsValidForThirtyMinutes() throws Exception {
        String token = jwtService.issue(teller, UserRole.TELLER, false);

        clock.now = NOW.plus(Duration.ofMinutes(30)).minusSeconds(1);
        assertThat(customers(token).getStatus()).isEqualTo(200);
        clock.now = NOW.plus(Duration.ofMinutes(30)).plusSeconds(1);
        assertError(customers(token), 401, "UNAUTHENTICATED");
    }

    @Test
    void missingOrForgedTokens_return401InErrorFormat() throws Exception {
        String valid = jwtService.issue(teller, UserRole.CUSTOMER, false);
        String[] parts = valid.split("\\.");
        String payload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
        assertThat(payload).contains("\"CUSTOMER\"");
        String asAdmin = base64(payload.replace("\"CUSTOMER\"", "\"ADMIN\""));
        String otherKey = new JwtService(new NimbusJwtEncoder(new ImmutableSecret<>(
                new SecretKeySpec("k".repeat(32).getBytes(StandardCharsets.UTF_8), "HmacSHA256"))), clock)
                .issue(teller, UserRole.TELLER, false);

        assertError(send(get("/customers")), 401, "UNAUTHENTICATED");
        for (String token : List.of("abc", otherKey,
                parts[0] + "." + asAdmin + "." + parts[2],
                base64("{\"alg\":\"none\"}") + "." + asAdmin + ".",
                parts[0] + "." + parts[1] + ".")) {
            assertError(customers(token), 401, "UNAUTHENTICATED");
        }
    }

    /** Header tam cua Sprint 2-3 khong con tac dung. */
    @Test
    void xUserIdHeader_isIgnored() throws Exception {
        assertError(send(get("/customers").header("X-User-Id", teller)), 401, "UNAUTHENTICATED");
    }

    private MockHttpServletResponse customers(String token) throws Exception {
        return send(get("/customers").header("Authorization", "Bearer " + token));
    }

    private MockHttpServletResponse login(String username, String password) throws Exception {
        return send(post("/auth/login").content(loginBody(username, password)));
    }

    private static String loginBody(String username, String password) {
        return "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}";
    }

    private MockHttpServletResponse send(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON)).andReturn().getResponse();
    }

    private static String base64(String text) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }

    private static String message(MockHttpServletResponse response) throws Exception {
        return JsonPath.read(response.getContentAsString(), "$.message");
    }

    private static void assertError(MockHttpServletResponse response, int status, String errorCode)
            throws Exception {
        String json = response.getContentAsString();
        assertThat(JsonPath.<java.util.Map<String, Object>>read(json, "$"))
                .containsOnlyKeys("status", "errorCode", "message", "timestamp")
                .containsEntry("status", status).containsEntry("errorCode", errorCode);
        assertThat(response.getStatus()).isEqualTo(status);
    }
}
