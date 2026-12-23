package com.kds.minibank;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import com.kds.minibank.config.AdminPasswordResetRunner;
import com.kds.minibank.dto.ResetPasswordResponse;
import com.kds.minibank.entity.UserRole;
import com.kds.minibank.service.PasswordService;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Cap lai mat khau ADMIN bang dong lenh (SRS muc 5.10), tren PostgreSQL that. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ExtendWith(OutputCaptureExtension.class)
class AdminPasswordResetTest {

    private static final String OLD_PASSWORD = "matkhau-cu-1";
    private static final String NEW_PASSWORD = "matkhau-moi-1";
    private static final Pattern PRINTED = Pattern.compile("Mat khau tam: +(\\S+)");

    @Autowired
    MockMvc mockMvc;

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

    @BeforeEach
    void setUp() {
        staff("admin", UserRole.ADMIN);
        staff("teller", UserRole.TELLER);
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM app_user");
    }

    @Test
    void command_replacesPasswordAndForcesAChange(CapturedOutput output) throws Exception {
        Map<String, Object> teller = stored("teller");

        assertThat(runCommand()).isZero();

        String temporary = printedPassword(output);
        assertError(login("admin", OLD_PASSWORD), 401, "INVALID_CREDENTIALS");
        String token = token("admin", temporary);
        assertError(customers(token), 403, "PASSWORD_CHANGE_REQUIRED");

        MockHttpServletResponse changed = change(token, temporary, NEW_PASSWORD);

        assertThat(changed.getStatus()).isEqualTo(200);
        assertThat(customers(JsonPath.read(changed.getContentAsString(), "$.accessToken")).getStatus()).isEqualTo(200);
        assertThat(stored("teller")).isEqualTo(teller);
    }

    /** BR-19. */
    @Test
    void br19_command_temporaryPasswordExpiresIn24Hours() {
        Instant before = Instant.now();

        assertThat(runCommand()).isZero();

        assertThat(expiry()).isBetween(before.plus(Duration.ofHours(24)).minusMillis(1),
                Instant.now().plus(Duration.ofHours(24)));
    }

    @Test
    void command_showsPasswordOnceAndNeverInTheLog(CapturedOutput output) {
        assertThat(runCommand()).isZero();

        String temporary = printedPassword(output);
        assertThat(output.getAll().lines().filter(line -> line.contains(temporary)))
                .singleElement().asString().startsWith("  Mat khau tam:");
        assertThat(output.getAll()).doesNotContain((String) stored("admin").get("password_hash"));
        assertThat(output.getAll().lines().filter(line -> line.contains("Cap lai mat khau ADMIN, id ")))
                .singleElement().asString().contains("WARN");
    }

    @Test
    void command_doesNotOpenAnHttpPort(CapturedOutput output) {
        assertThat(runCommand()).isZero();

        assertThat(output.getAll()).contains("Da cap lai mat khau ADMIN");
        assertThat(output.getAll()).doesNotContainPattern("Tomcat started on port \\d");
    }

    /** Co san bien moi truong MINIBANK_ADMIN_* cung khong duoc am tham tao ADMIN moi. */
    @Test
    void command_withoutAdmin_failsAndCreatesNothing(CapturedOutput output) {
        jdbc.update("DELETE FROM app_user WHERE role = 'ADMIN'");

        assertThat(runCommand("--minibank.staff.admin.username=admin", "--minibank.staff.admin.password=khoi-tao-1"))
                .isEqualTo(1);

        assertThat(jdbc.queryForObject("SELECT count(*) FROM app_user WHERE role = 'ADMIN'", Integer.class)).isZero();
        assertThat(output.getAll()).contains("hien co 0").doesNotContain("Mat khau tam:");
    }

    @Test
    void command_withSeveralAdmins_failsAndChangesNothing(CapturedOutput output) {
        staff("admin-2", UserRole.ADMIN);
        Map<String, Object> first = stored("admin");
        Map<String, Object> second = stored("admin-2");

        assertThat(runCommand()).isEqualTo(1);

        assertThat(stored("admin")).isEqualTo(first);
        assertThat(stored("admin-2")).isEqualTo(second);
        assertThat(output.getAll()).contains("hien co 2").doesNotContain("Mat khau tam:");
    }

    /** ADMIN (hoac nguoi biet mat khau cu) dang doi mat khau cung luc: mat khau tam vua cap phai thang. */
    @Test
    @SuppressWarnings("unchecked")
    void changeWaitingForReset_failsAndKeepsTheTemporaryPassword() throws Exception {
        String token = token("admin", OLD_PASSWORD);
        try (ExecutorService executor = Executors.newSingleThreadExecutor()) {
            Future<MockHttpServletResponse>[] change = new Future[1];
            ResetPasswordResponse reset = transactions.execute(status -> {
                ResetPasswordResponse response = passwordService.resetAdmin();
                change[0] = executor.submit(() -> change(token, OLD_PASSWORD, NEW_PASSWORD));
                awaitBlockedSession();
                return response;
            });

            assertError(change[0].get(30, TimeUnit.SECONDS), 400, "WRONG_CURRENT_PASSWORD");
            assertThat(login("admin", reset.temporaryPassword()).getStatus()).isEqualTo(200);
            assertError(login("admin", NEW_PASSWORD), 401, "INVALID_CREDENTIALS");
        }
    }

    @Test
    void onlyTheExactOptionStartsTheCommand() {
        assertThat(AdminPasswordResetRunner.isRequested(new String[] {"--reset-admin-password"})).isTrue();
        assertThat(AdminPasswordResetRunner.isRequested(new String[] {})).isFalse();
        assertThat(AdminPasswordResetRunner.isRequested(new String[] {"reset-admin-password", "--server.port=1"}))
                .isFalse();
    }

    /** Khoi dong mot ung dung rieng noi vao cung database, giong nhu khi go lenh. */
    private int runCommand(String... extra) {
        String[] args = Stream.concat(Stream.of("--reset-admin-password",
                "--spring.datasource.url=" + postgres.getJdbcUrl(),
                "--spring.datasource.username=" + postgres.getUsername(),
                "--spring.datasource.password=" + postgres.getPassword()), Stream.of(extra))
                .toArray(String[]::new);
        return AdminPasswordResetRunner.run(args);
    }

    private static String printedPassword(CapturedOutput output) {
        Matcher matcher = PRINTED.matcher(output.getOut());
        assertThat(matcher.find()).as("khong thay mat khau tam tren man hinh").isTrue();
        return matcher.group(1);
    }

    private Instant expiry() {
        return jdbc.queryForObject("SELECT temp_password_expires_at FROM app_user WHERE username = 'admin'",
                OffsetDateTime.class).toInstant();
    }

    private Map<String, Object> stored(String username) {
        return jdbc.queryForMap("SELECT * FROM app_user WHERE username = ?", username);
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

    private MockHttpServletResponse customers(String token) throws Exception {
        return send(get("/customers").header("Authorization", "Bearer " + token));
    }

    private MockHttpServletResponse change(String token, String current, String next) throws Exception {
        return send(post("/auth/change-password").header("Authorization", "Bearer " + token)
                .content("{\"currentPassword\":\"" + current + "\",\"newPassword\":\"" + next + "\"}"));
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

    private static void assertError(MockHttpServletResponse response, int status, String errorCode)
            throws Exception {
        assertThat(JsonPath.<String>read(response.getContentAsString(), "$.errorCode")).isEqualTo(errorCode);
        assertThat(response.getStatus()).isEqualTo(status);
    }

    private void staff(String username, UserRole role) {
        jdbc.update("INSERT INTO app_user (username, password_hash, role, must_change_password) VALUES (?, ?, ?, false)",
                username, passwordEncoder.encode(OLD_PASSWORD), role.name());
    }
}
