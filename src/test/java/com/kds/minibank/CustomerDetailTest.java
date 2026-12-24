package com.kds.minibank;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.jayway.jsonpath.JsonPath;
import com.kds.minibank.entity.UserRole;
import com.kds.minibank.service.JwtService;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

/** UC-03, GET /customers/{id}: tu HTTP toi PostgreSQL that. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class CustomerDetailTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtService jwtService;

    @Autowired
    JdbcTemplate jdbc;

    long an;

    @BeforeEach
    void setUp() {
        an = customer("Nguyễn Văn An", "001200000001", "an@example.com");
        customer("Trần Bình", "001200000002", "binh@example.com");
    }

    @AfterEach
    void cleanUp() {
        for (String table : List.of("app_user", "customer")) {
            jdbc.update("DELETE FROM " + table);
        }
    }

    @ParameterizedTest
    @EnumSource(value = UserRole.class, names = {"TELLER", "ADMIN"})
    void staffSeesTheRequestedCustomer(UserRole role) throws Exception {
        MockHttpServletResponse response = customerAs(user("nhan-vien", role, null), role, String.valueOf(an));

        assertThat(response.getStatus()).isEqualTo(200);
        String json = response.getContentAsString();
        assertThat(JsonPath.<Integer>read(json, "$.id")).isEqualTo((int) an);
        assertThat(JsonPath.<String>read(json, "$.fullName")).isEqualTo("Nguyễn Văn An");
        assertThat(JsonPath.<String>read(json, "$.dateOfBirth")).isEqualTo("2000-01-01");
        assertThat(JsonPath.<String>read(json, "$.idNumber")).isEqualTo("001200000001");
        assertThat(JsonPath.<String>read(json, "$.email")).isEqualTo("an@example.com");
        assertThat(JsonPath.<String>read(json, "$.phone")).isEqualTo("0900000001");
        assertThat(json).doesNotContain("password", "Password");
    }

    @Test
    void unknownCustomer_isNotFound() throws Exception {
        long admin = user("quan-tri", UserRole.ADMIN, null);

        assertError(customerAs(admin, UserRole.ADMIN, "999999999"), 404, "CUSTOMER_NOT_FOUND");
    }

    @Test
    void idThatIsNotANumber_isRejected() throws Exception {
        long admin = user("quan-tri", UserRole.ADMIN, null);

        assertError(customerAs(admin, UserRole.ADMIN, "abc"), 400, "VALIDATION_ERROR");
    }

    /** Khach khong xem duoc qua API nay, ke ca ho so cua chinh minh. */
    @Test
    void customer_isDenied() throws Exception {
        long user = user("an@example.com", UserRole.CUSTOMER, an);

        assertError(customerAs(user, UserRole.CUSTOMER, String.valueOf(an)), 403, "ACCESS_DENIED");
    }

    @Test
    void withoutToken_isUnauthenticated() throws Exception {
        assertError(mockMvc.perform(get("/customers/" + an)).andReturn().getResponse(), 401, "UNAUTHENTICATED");
    }

    private MockHttpServletResponse customerAs(long userId, UserRole role, String id) throws Exception {
        return mockMvc.perform(get("/customers/" + id)
                .header("Authorization", "Bearer " + jwtService.issue(userId, role, false)))
                .andReturn().getResponse();
    }

    private static void assertError(MockHttpServletResponse response, int status, String errorCode)
            throws Exception {
        assertThat(JsonPath.<String>read(response.getContentAsString(), "$.errorCode")).isEqualTo(errorCode);
        assertThat(response.getStatus()).isEqualTo(status);
    }

    private long customer(String fullName, String idNumber, String email) {
        return jdbc.queryForObject("""
                INSERT INTO customer (full_name, date_of_birth, id_number, email, phone, created_at)
                VALUES (?, DATE '2000-01-01', ?, ?, '0900000001', now()) RETURNING id
                """, Long.class, fullName, idNumber, email);
    }

    private long user(String username, UserRole role, Long customerId) {
        return jdbc.queryForObject("""
                INSERT INTO app_user (username, password_hash, role, customer_id, must_change_password)
                VALUES (?, 'x', ?, ?, false) RETURNING id
                """, Long.class, username, role.name(), customerId);
    }
}
