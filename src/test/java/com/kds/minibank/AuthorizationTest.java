package com.kds.minibank;

import static com.kds.minibank.entity.UserRole.ADMIN;
import static com.kds.minibank.entity.UserRole.CUSTOMER;
import static com.kds.minibank.entity.UserRole.TELLER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import com.jayway.jsonpath.JsonPath;
import com.kds.minibank.entity.UserRole;
import com.kds.minibank.service.JwtService;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/** Phan quyen theo SRS muc 2.3 va quyen so huu cua UC-05, 09, 10, tren PostgreSQL that. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AuthorizationTest {

    private static final Set<UserRole> STAFF = Set.of(TELLER, ADMIN);
    private static final Set<UserRole> EVERYONE = Set.of(CUSTOMER, TELLER, ADMIN);

    /** Chep tu SRS muc 2.3 va 8.2. Them API moi thi phai khai bao vai tro o day. */
    private static final Map<String, Set<UserRole>> ALLOWED = Map.ofEntries(
            Map.entry("POST /customers", STAFF),
            Map.entry("GET /customers", STAFF),
            Map.entry("GET /customers/{id}", STAFF),
            Map.entry("POST /customers/search", STAFF),
            Map.entry("GET /customers/{id}/accounts", STAFF),
            Map.entry("POST /customers/{id}/reset-password", STAFF),
            Map.entry("POST /accounts", STAFF),
            Map.entry("GET /accounts", Set.of(CUSTOMER)),
            Map.entry("GET /accounts/{id}", EVERYONE),
            Map.entry("PATCH /accounts/{id}", Set.of(ADMIN)),
            Map.entry("POST /accounts/{id}/deposits", STAFF),
            Map.entry("POST /accounts/{id}/withdrawals", STAFF),
            Map.entry("POST /transfers", Set.of(CUSTOMER)),
            Map.entry("GET /accounts/{id}/transactions", EVERYONE),
            Map.entry("GET /transactions/{id}", EVERYONE),
            Map.entry("POST /staff", Set.of(ADMIN)),
            Map.entry("GET /staff", Set.of(ADMIN)),
            Map.entry("PATCH /staff/{id}", Set.of(ADMIN)),
            Map.entry("POST /staff/{id}/reset-password", Set.of(ADMIN)),
            Map.entry("GET /reports/overview", Set.of(ADMIN)),
            Map.entry("GET /account-status-logs", Set.of(ADMIN)),
            Map.entry("GET /recipients/lookup", Set.of(CUSTOMER)),
            Map.entry("GET /recipients", Set.of(CUSTOMER)),
            Map.entry("POST /recipients", Set.of(CUSTOMER)),
            Map.entry("DELETE /recipients/{id}", Set.of(CUSTOMER)));

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtService jwtService;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping mappings;

    long teller;
    long admin;
    long alice;
    long bob;
    long carol;
    /** a, a2 cua Alice; b cua Bob. Carol khong co tai khoan. */
    long a;
    long a2;
    long b;

    @BeforeEach
    void setUp() {
        teller = user("teller-1", TELLER, null);
        admin = user("admin-1", ADMIN, null);
        long aliceCustomer = customer("001200000001", "alice@example.com");
        long bobCustomer = customer("001200000002", "bob@example.com");
        alice = user("alice@example.com", CUSTOMER, aliceCustomer);
        bob = user("bob@example.com", CUSTOMER, bobCustomer);
        carol = user("carol@example.com", CUSTOMER, customer("001200000003", "carol@example.com"));
        a = account(aliceCustomer, "9000000001");
        a2 = account(aliceCustomer, "9000000002");
        b = account(bobCustomer, "9000000003");
    }

    @AfterEach
    void cleanUp() {
        for (String table : List.of("account_entry", "account_transaction", "account", "app_user", "customer")) {
            jdbc.update("DELETE FROM " + table);
        }
    }

    @Test
    void everyEndpointIsListedInTheRoleTable() {
        Set<String> actual = new TreeSet<>();
        mappings.getHandlerMethods().forEach((info, handler) -> {
            if (handler.getBeanType().getPackageName().startsWith("com.kds.minibank")) {
                info.getMethodsCondition().getMethods().forEach(method ->
                        info.getPatternValues().forEach(pattern -> actual.add(method + " " + pattern)));
            }
        });
        actual.remove("POST /auth/login");
        // Goi duoc khi con mat khau tam, nen kiem tra rieng o br19_...
        actual.remove("POST /auth/change-password");

        assertThat(actual).isEqualTo(new TreeSet<>(ALLOWED.keySet()));
    }

    @Test
    void rolesFollowTheSrsTable() throws Exception {
        for (var endpoint : ALLOWED.entrySet()) {
            for (UserRole role : UserRole.values()) {
                String code = errorCode(call(endpoint.getKey(), token(role, false)));
                if (endpoint.getValue().contains(role)) {
                    assertThat(code).as(role + " " + endpoint.getKey())
                            .isNotIn("ACCESS_DENIED", "UNAUTHENTICATED", "PASSWORD_CHANGE_REQUIRED");
                } else {
                    assertThat(code).as(role + " " + endpoint.getKey()).isEqualTo("ACCESS_DENIED");
                }
            }
        }
    }

    @Test
    void everyEndpointNeedsAToken() throws Exception {
        for (String endpoint : ALLOWED.keySet()) {
            MockHttpServletResponse response = call(endpoint, null);
            assertThat(errorCode(response)).as(endpoint).isEqualTo("UNAUTHENTICATED");
            assertThat(response.getStatus()).as(endpoint).isEqualTo(401);
        }
    }

    /** Uu tien hon loi sai vai tro, va ap dung ca voi duong dan khong ton tai. */
    @ParameterizedTest
    @EnumSource(UserRole.class)
    void br19_tokenThatMustChangePassword_isRejectedEverywhere(UserRole role) throws Exception {
        for (String endpoint : ALLOWED.keySet()) {
            MockHttpServletResponse response = call(endpoint, token(role, true));
            assertThat(errorCode(response)).as(endpoint).isEqualTo("PASSWORD_CHANGE_REQUIRED");
            assertThat(response.getStatus()).as(endpoint).isEqualTo(403);
        }
        assertError(call("GET /khong-co", token(role, true)), 403, "PASSWORD_CHANGE_REQUIRED");
        // UC-13 la API duy nhat khong bi chan
        assertThat(errorCode(call("POST /auth/change-password", token(role, true))))
                .isNotIn("PASSWORD_CHANGE_REQUIRED", "ACCESS_DENIED", "UNAUTHENTICATED");
    }

    @Test
    void unknownUrlAndWrongMethod_keepTheirErrorsAfterLogin() throws Exception {
        assertError(call("GET /khong-co", token(TELLER, false)), 404, "RESOURCE_NOT_FOUND");
        assertError(call("POST /accounts/{id}", token(TELLER, false)), 405, "METHOD_NOT_ALLOWED");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/accounts/%d", "/accounts/%d/transactions"})
    void uc05_uc09_customerSeesOnlyOwnAccounts_staffSeesAll(String url) throws Exception {
        long unknown = b + 1000;

        assertThat(read(alice, CUSTOMER, url.formatted(a)).getStatus()).isEqualTo(200);
        MockHttpServletResponse notMine = read(alice, CUSTOMER, url.formatted(b));
        MockHttpServletResponse missing = read(alice, CUSTOMER, url.formatted(unknown));
        assertError(notMine, 403, "ACCOUNT_ACCESS_DENIED");
        assertError(missing, 403, "ACCOUNT_ACCESS_DENIED");
        assertThat(message(missing)).isEqualTo(message(notMine));

        assertThat(read(teller, TELLER, url.formatted(b)).getStatus()).isEqualTo(200);
        assertThat(read(admin, ADMIN, url.formatted(a)).getStatus()).isEqualTo(200);
        assertError(read(teller, TELLER, url.formatted(unknown)), 404, "ACCOUNT_NOT_FOUND");
    }

    /** Q5: khoa chi chan giao dich. */
    @ParameterizedTest
    @ValueSource(strings = {"LOCKED", "CLOSED"})
    void customerStillSeesOwnInactiveAccount(String status) throws Exception {
        long transaction = cash(a, 500);
        jdbc.update("UPDATE account SET status = ? WHERE id = ?", status, a);

        MockHttpServletResponse account = read(alice, CUSTOMER, "/accounts/" + a);
        assertThat(JsonPath.<Integer>read(account.getContentAsString(), "$.balance")).isEqualTo(500);
        assertThat(JsonPath.<String>read(account.getContentAsString(), "$.status")).isEqualTo(status);
        assertThat(JsonPath.<Integer>read(read(alice, CUSTOMER, "/accounts/" + a + "/transactions")
                .getContentAsString(), "$.totalItems")).isEqualTo(1);
        assertThat(read(alice, CUSTOMER, "/transactions/" + transaction).getStatus()).isEqualTo(200);
    }

    @Test
    void uc10_customerNeverSeesTheOtherSidesBalance() throws Exception {
        cash(a, 500);
        long transfer = transfer(a, "9000000003", 200);

        assertBalances(read(alice, CUSTOMER, "/transactions/" + transfer), 300, null);
        assertBalances(read(bob, CUSTOMER, "/transactions/" + transfer), null, 200);
        assertBalances(read(teller, TELLER, "/transactions/" + transfer), 300, 200);
        assertBalances(read(admin, ADMIN, "/transactions/" + transfer), 300, 200);
    }

    @Test
    void uc10_customerOwningBothSides_seesBothBalances() throws Exception {
        cash(a, 500);

        assertBalances(read(alice, CUSTOMER, "/transactions/" + transfer(a, "9000000002", 200)), 300, 200);
    }

    @Test
    void uc10_unrelatedOrUnknownTransaction_isDeniedIdentically() throws Exception {
        long deposit = cash(a, 500);
        long transfer = transfer(a, "9000000003", 200);

        MockHttpServletResponse missing = read(carol, CUSTOMER, "/transactions/" + (transfer + 1000));
        assertError(missing, 403, "ACCOUNT_ACCESS_DENIED");
        for (long id : List.of(deposit, transfer)) {
            MockHttpServletResponse response = read(carol, CUSTOMER, "/transactions/" + id);
            assertError(response, 403, "ACCOUNT_ACCESS_DENIED");
            assertThat(message(response)).isEqualTo(message(missing));
        }
        assertError(read(bob, CUSTOMER, "/transactions/" + deposit), 403, "ACCOUNT_ACCESS_DENIED");
        assertError(read(teller, TELLER, "/transactions/" + (transfer + 1000)), 404, "TRANSACTION_NOT_FOUND");
    }

    @Test
    void tokenOfDeletedUser_isUnauthenticated() throws Exception {
        assertError(read(carol + 1000, CUSTOMER, "/accounts/" + a), 401, "UNAUTHENTICATED");
    }

    private static void assertBalances(MockHttpServletResponse response, Integer from, Integer to) throws Exception {
        assertThat(response.getStatus()).isEqualTo(200);
        String json = response.getContentAsString();
        Map<String, Object> fromSide = JsonPath.read(json, "$.from");
        Map<String, Object> toSide = JsonPath.read(json, "$.to");
        assertThat(fromSide).containsKey("accountNumber").containsEntry("balanceAfter", from);
        assertThat(toSide).containsKey("accountNumber").containsEntry("balanceAfter", to);
    }

    /** endpoint dang "GET /accounts/{id}"; dung id khong ton tai va body rong. */
    private MockHttpServletResponse call(String endpoint, String token) throws Exception {
        String[] parts = endpoint.split(" ");
        MockHttpServletRequestBuilder request =
                request(HttpMethod.valueOf(parts[0]), parts[1].replace("{id}", "999999999")).content("{}");
        return send(token == null ? request : request.header("Authorization", "Bearer " + token));
    }

    private String token(UserRole role, boolean mustChangePassword) {
        long id = switch (role) {
            case CUSTOMER -> alice;
            case TELLER -> teller;
            case ADMIN -> admin;
        };
        return jwtService.issue(id, role, mustChangePassword);
    }

    private MockHttpServletResponse read(long userId, UserRole role, String url) throws Exception {
        return send(get(url).header("Authorization", "Bearer " + jwtService.issue(userId, role, false)));
    }

    private long cash(long accountId, long amount) throws Exception {
        return transactionId(send(post("/accounts/" + accountId + "/deposits").header("Idempotency-Key", "d1")
                .header("Authorization", "Bearer " + token(TELLER, false)).content("{\"amount\":" + amount + "}")));
    }

    private long transfer(long from, String to, long amount) throws Exception {
        return transactionId(send(post("/transfers").header("Idempotency-Key", "t1")
                .header("Authorization", "Bearer " + token(CUSTOMER, false))
                .content("{\"fromAccountId\":" + from + ",\"toAccountNumber\":\"" + to + "\",\"amount\":" + amount + "}")));
    }

    private static long transactionId(MockHttpServletResponse response) throws Exception {
        assertThat(response.getStatus()).isEqualTo(201);
        return JsonPath.<Number>read(response.getContentAsString(), "$.transactionId").longValue();
    }

    private MockHttpServletResponse send(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON)).andReturn().getResponse();
    }

    /** null neu khong phai response loi. */
    private static String errorCode(MockHttpServletResponse response) throws Exception {
        return response.getStatus() < 400 ? null : JsonPath.read(response.getContentAsString(), "$.errorCode");
    }

    private static String message(MockHttpServletResponse response) throws Exception {
        return JsonPath.read(response.getContentAsString(), "$.message");
    }

    private static void assertError(MockHttpServletResponse response, int status, String errorCode)
            throws Exception {
        assertThat(errorCode(response)).isEqualTo(errorCode);
        assertThat(response.getStatus()).isEqualTo(status);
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

    private long account(long customer, String number) {
        return jdbc.queryForObject("""
                INSERT INTO account (account_number, customer_id, balance, status, version, created_at)
                VALUES (?, ?, 0, 'ACTIVE', 0, now()) RETURNING id
                """, Long.class, number, customer);
    }
}
