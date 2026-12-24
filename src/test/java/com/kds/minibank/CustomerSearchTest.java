package com.kds.minibank;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import com.kds.minibank.entity.UserRole;
import com.kds.minibank.service.JwtService;
import java.nio.charset.StandardCharsets;
import java.util.List;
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
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

/** UC-03, POST /customers/search: tu HTTP toi PostgreSQL that. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ExtendWith(OutputCaptureExtension.class)
class CustomerSearchTest {

    private static final String AN_ID_NUMBER = "001200000001";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtService jwtService;

    @Autowired
    JdbcTemplate jdbc;

    long an;
    long teller;

    @BeforeEach
    void setUp() {
        an = customer("Nguyễn Văn An", AN_ID_NUMBER, "an@example.com");
        long binh = customer("Trần Bình", "001200000002", "binh@example.com");
        account("9000000001", an, "ACTIVE");
        account("9000000002", an, "CLOSED");
        account("9000000003", an, "LOCKED");
        account("9000000004", binh, "ACTIVE");
        teller = user("quay-1", UserRole.TELLER, null);
    }

    @AfterEach
    void cleanUp() {
        for (String table : List.of("account", "app_user", "customer")) {
            jdbc.update("DELETE FROM " + table);
        }
    }

    /** Tai khoan da khoa hoac da dong van tim ra chu tai khoan, va moi khach chi ra mot lan. */
    @ParameterizedTest
    @ValueSource(strings = {"9000000001", "9000000002", "9000000003"})
    void byAccountNumber_returnsTheOwner(String accountNumber) throws Exception {
        assertOnlyAn(search("{\"accountNumber\":\"" + accountNumber + "\"}"));
    }

    @Test
    void byIdNumber_returnsTheCustomer() throws Exception {
        assertOnlyAn(search("{\"idNumber\":\"" + AN_ID_NUMBER + "\"}"));
    }

    @Test
    void admin_canSearchToo() throws Exception {
        long admin = user("quan-tri", UserRole.ADMIN, null);

        assertOnlyAn(searchAs(admin, UserRole.ADMIN, "{\"accountNumber\":\"9000000001\"}"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"accountNumber\":\"9000000099\"}", "{\"idNumber\":\"001200000099\"}"})
    void noMatch_returnsEmptyPage(String body) throws Exception {
        MockHttpServletResponse response = search(body);

        assertThat(response.getStatus()).isEqualTo(200);
        String json = response.getContentAsString();
        assertThat(JsonPath.<List<?>>read(json, "$.items")).isEmpty();
        assertThat(JsonPath.<Integer>read(json, "$.totalItems")).isZero();
        assertThat(JsonPath.<Integer>read(json, "$.totalPages")).isZero();
    }

    /** Thieu ca hai, gui ca hai, khong du chu so (khong cho do tung phan), ky tu dai dien. */
    @ParameterizedTest
    @ValueSource(strings = {
        "{}",
        "{\"accountNumber\":null,\"idNumber\":null}",
        "{\"accountNumber\":\"9000000001\",\"idNumber\":\"001200000001\"}",
        "{\"accountNumber\":\"900000000\"}",
        "{\"accountNumber\":\"90000000011\"}",
        "{\"accountNumber\":\"900000000%\"}",
        "{\"accountNumber\":\"\"}",
        "{\"idNumber\":\"00120000000\"}",
        "{\"idNumber\":\"0012 0000 0001\"}",
        "{\"idNumber\":\"00120000000_\"}"
    })
    void invalidCriteria_isRejected(String body) throws Exception {
        assertError(search(body), 400, "VALIDATION_ERROR");
    }

    @Test
    void customer_isDenied() throws Exception {
        long user = user("an@example.com", UserRole.CUSTOMER, an);

        assertError(searchAs(user, UserRole.CUSTOMER, "{\"accountNumber\":\"9000000004\"}"), 403, "ACCESS_DENIED");
    }

    @Test
    void withoutToken_isUnauthenticated() throws Exception {
        MockHttpServletResponse response = mockMvc.perform(post("/customers/search")
                .contentType(MediaType.APPLICATION_JSON).content("{\"idNumber\":\"" + AN_ID_NUMBER + "\"}"))
                .andReturn().getResponse();

        assertError(response, 401, "UNAUTHENTICATED");
    }

    /** CCCD khong nam trong log, ke ca khi tim thay, nhap sai hay gui thua truong. */
    @Test
    void idNumber_isNeverLoggedNorEchoedInErrors(CapturedOutput output) throws Exception {
        assertOnlyAn(search("{\"idNumber\":\"" + AN_ID_NUMBER + "\"}"));
        String tooLong = search("{\"idNumber\":\"" + AN_ID_NUMBER + "7\"}").getContentAsString();
        String both = search("{\"accountNumber\":\"9000000001\",\"idNumber\":\"" + AN_ID_NUMBER + "\"}")
                .getContentAsString();
        String brokenJson = search("{\"idNumber\":\"" + AN_ID_NUMBER).getContentAsString();

        assertThat(List.of(tooLong, both, brokenJson)).allSatisfy(json ->
                assertThat(json).contains("errorCode").doesNotContain(AN_ID_NUMBER));
        assertThat(output).contains("/customers/search").doesNotContain(AN_ID_NUMBER);
    }

    private void assertOnlyAn(MockHttpServletResponse response) throws Exception {
        assertThat(response.getStatus()).isEqualTo(200);
        String json = response.getContentAsString(StandardCharsets.UTF_8);
        assertThat(JsonPath.<List<Integer>>read(json, "$.items[*].id")).containsExactly((int) an);
        assertThat(JsonPath.<String>read(json, "$.items[0].fullName")).isEqualTo("Nguyễn Văn An");
        assertThat(JsonPath.<Integer>read(json, "$.totalItems")).isEqualTo(1);
        assertThat(json).doesNotContain("password", "Password");
    }

    private static void assertError(MockHttpServletResponse response, int status, String errorCode)
            throws Exception {
        assertThat(JsonPath.<String>read(response.getContentAsString(), "$.errorCode")).isEqualTo(errorCode);
        assertThat(response.getStatus()).isEqualTo(status);
    }

    private MockHttpServletResponse search(String body) throws Exception {
        return searchAs(teller, UserRole.TELLER, body);
    }

    private MockHttpServletResponse searchAs(long userId, UserRole role, String body) throws Exception {
        return mockMvc.perform(post("/customers/search")
                .header("Authorization", "Bearer " + jwtService.issue(userId, role, false))
                .contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn().getResponse();
    }

    private long customer(String fullName, String idNumber, String email) {
        return jdbc.queryForObject("""
                INSERT INTO customer (full_name, date_of_birth, id_number, email, phone, created_at)
                VALUES (?, DATE '2000-01-01', ?, ?, '0900000001', now()) RETURNING id
                """, Long.class, fullName, idNumber, email);
    }

    private void account(String number, long customerId, String status) {
        jdbc.update("""
                INSERT INTO account (account_number, customer_id, balance, status, version, created_at)
                VALUES (?, ?, 0, ?, 0, now())
                """, number, customerId, status);
    }

    private long user(String username, UserRole role, Long customerId) {
        return jdbc.queryForObject("""
                INSERT INTO app_user (username, password_hash, role, customer_id, must_change_password)
                VALUES (?, 'x', ?, ?, false) RETURNING id
                """, Long.class, username, role.name(), customerId);
    }
}
