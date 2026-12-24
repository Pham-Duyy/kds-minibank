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
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

/** UC-19, tu HTTP toi PostgreSQL that. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class MyAccountsTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtService jwtService;

    @Autowired
    JdbcTemplate jdbc;

    long aliceCustomer;
    long alice;
    long bob;
    long carol;

    @BeforeEach
    void setUp() {
        aliceCustomer = customer("001200000001", "alice@example.com");
        long bobCustomer = customer("001200000002", "bob@example.com");
        alice = user("alice@example.com", UserRole.CUSTOMER, aliceCustomer);
        bob = user("bob@example.com", UserRole.CUSTOMER, bobCustomer);
        carol = user("carol@example.com", UserRole.CUSTOMER, customer("001200000003", "carol@example.com"));
        account(aliceCustomer, "9000000001", 500, "ACTIVE");
        account(bobCustomer, "9000000002", 900, "ACTIVE");
        account(aliceCustomer, "9000000003", 700, "LOCKED");
        account(aliceCustomer, "9000000004", 0, "CLOSED");
    }

    @AfterEach
    void cleanUp() {
        for (String table : List.of("account", "app_user", "customer")) {
            jdbc.update("DELETE FROM " + table);
        }
    }

    @Test
    void customerSeesExactlyOwnAccountsIncludingLockedAndClosed() throws Exception {
        MockHttpServletResponse response = list(alice, UserRole.CUSTOMER, "");

        assertThat(response.getStatus()).isEqualTo(200);
        String json = response.getContentAsString();
        assertThat(JsonPath.<List<String>>read(json, "$.items[*].accountNumber"))
                .containsExactly("9000000001", "9000000003", "9000000004");
        assertThat(JsonPath.<List<String>>read(json, "$.items[*].status"))
                .containsExactly("ACTIVE", "LOCKED", "CLOSED");
        assertThat(JsonPath.<List<Integer>>read(json, "$.items[*].balance")).containsExactly(500, 700, 0);
        assertThat(JsonPath.<Integer>read(json, "$.totalItems")).isEqualTo(3);

        assertThat(numbers(list(bob, UserRole.CUSTOMER, ""))).containsExactly("9000000002");
    }

    @Test
    void customerWithoutAccounts_getsAnEmptyList() throws Exception {
        MockHttpServletResponse response = list(carol, UserRole.CUSTOMER, "");

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(numbers(response)).isEmpty();
    }

    /** Khong co tham so nao cho phep chon khach hang khac. */
    @Test
    void customerIdInTheQuery_isIgnored() throws Exception {
        assertThat(numbers(list(bob, UserRole.CUSTOMER, "?customerId=" + aliceCustomer)))
                .containsExactly("9000000002");
    }

    @Test
    void paging() throws Exception {
        MockHttpServletResponse response = list(alice, UserRole.CUSTOMER, "?page=1&size=2");

        assertThat(numbers(response)).containsExactly("9000000004");
        assertThat(JsonPath.<Integer>read(response.getContentAsString(), "$.totalPages")).isEqualTo(2);
    }

    @ParameterizedTest
    @ValueSource(strings = {"page=-1", "page=1000001", "size=0", "size=101", "size=abc"})
    void invalidPaging_isRejected(String query) throws Exception {
        assertError(list(alice, UserRole.CUSTOMER, "?" + query), 400, "VALIDATION_ERROR");
    }

    @ParameterizedTest
    @EnumSource(value = UserRole.class, names = {"TELLER", "ADMIN"})
    void staff_isDenied(UserRole role) throws Exception {
        assertError(list(user("nhan-vien", role, null), role, ""), 403, "ACCESS_DENIED");
    }

    @Test
    void withoutToken_isUnauthenticated() throws Exception {
        assertError(mockMvc.perform(get("/accounts")).andReturn().getResponse(), 401, "UNAUTHENTICATED");
    }

    private MockHttpServletResponse list(long userId, UserRole role, String query) throws Exception {
        return mockMvc.perform(get("/accounts" + query)
                .header("Authorization", "Bearer " + jwtService.issue(userId, role, false)))
                .andReturn().getResponse();
    }

    private static List<String> numbers(MockHttpServletResponse response) throws Exception {
        return JsonPath.read(response.getContentAsString(), "$.items[*].accountNumber");
    }

    private static void assertError(MockHttpServletResponse response, int status, String errorCode)
            throws Exception {
        assertThat(JsonPath.<String>read(response.getContentAsString(), "$.errorCode")).isEqualTo(errorCode);
        assertThat(response.getStatus()).isEqualTo(status);
    }

    private long customer(String idNumber, String email) {
        return jdbc.queryForObject("""
                INSERT INTO customer (full_name, date_of_birth, id_number, email, phone, created_at)
                VALUES ('An', DATE '2000-01-01', ?, ?, '0900000001', now()) RETURNING id
                """, Long.class, idNumber, email);
    }

    private long user(String username, UserRole role, Long customerId) {
        return jdbc.queryForObject("""
                INSERT INTO app_user (username, password_hash, role, customer_id, must_change_password)
                VALUES (?, 'x', ?, ?, false) RETURNING id
                """, Long.class, username, role.name(), customerId);
    }

    private void account(long customer, String number, long balance, String status) {
        jdbc.update("""
                INSERT INTO account (account_number, customer_id, balance, status, version, created_at)
                VALUES (?, ?, ?, ?, 0, now())
                """, number, customer, balance, status);
    }
}
