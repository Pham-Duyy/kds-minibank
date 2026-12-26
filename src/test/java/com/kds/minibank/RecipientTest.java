package com.kds.minibank;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import com.kds.minibank.entity.UserRole;
import com.kds.minibank.service.JwtService;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** UC-22, UC-23 tu HTTP toi PostgreSQL that. Khong dung @Transactional vi can commit that de test dong thoi. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class RecipientTest {

    private static final String ALICE_ACCOUNT = "9000000001";
    private static final String BOB_ACCOUNT = "9000000002";
    private static final String BOB_ACCOUNT_2 = "9000000003";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtService jwtService;

    @Autowired
    JdbcTemplate jdbc;

    long alice;
    long bob;

    @BeforeEach
    void setUp() {
        long aliceCustomer = customer("001200000001", "alice@example.com", "Trần Thị Bình");
        long bobCustomer = customer("001200000002", "bob@example.com", "Nguyễn Văn An");
        alice = user("alice@example.com", aliceCustomer);
        bob = user("bob@example.com", bobCustomer);
        account(aliceCustomer, ALICE_ACCOUNT);
        account(bobCustomer, BOB_ACCOUNT);
        account(bobCustomer, BOB_ACCOUNT_2);
    }

    @AfterEach
    void cleanUp() {
        for (String table : List.of("saved_recipient", "account", "app_user", "customer")) {
            jdbc.update("DELETE FROM " + table);
        }
    }

    // ---------- UC-22: tra ten ----------

    /** So sanh ca body: khong co ten day du, email, so du, trang thai hay ma khach hang. */
    @Test
    void lookup_returnsOnlyTheMaskedName() throws Exception {
        MockHttpServletResponse response = lookup(BOB_ACCOUNT);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(JsonPath.<Map<String, Object>>read(body(response), "$"))
                .isEqualTo(Map.of("accountNumber", BOB_ACCOUNT, "maskedName", "N. V. An"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"LOCKED", "CLOSED"})
    void lookup_doesNotRevealTheAccountStatus(String status) throws Exception {
        String whenActive = body(lookup(BOB_ACCOUNT));
        jdbc.update("UPDATE account SET status = ? WHERE account_number = ?", status, BOB_ACCOUNT);

        MockHttpServletResponse response = lookup(BOB_ACCOUNT);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(body(response)).isEqualTo(whenActive);
    }

    @Test
    void lookup_unknownAccount() throws Exception {
        assertError(lookup("9999999999"), 404, "DESTINATION_ACCOUNT_NOT_FOUND");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "123", "90000000021", "900000000a", "9000 00000"})
    void lookup_badAccountNumber(String number) throws Exception {
        assertError(lookup(number), 400, "VALIDATION_ERROR");
    }

    @Test
    void lookup_withoutAccountNumber() throws Exception {
        assertError(send(get("/recipients/lookup"), alice), 400, "VALIDATION_ERROR");
    }

    // ---------- UC-23: danh ba ----------

    @Test
    void save_thenList() throws Exception {
        MockHttpServletResponse saved = save(alice, BOB_ACCOUNT, "  Anh An  ");

        assertThat(saved.getStatus()).isEqualTo(201);
        Map<String, Object> recipient = JsonPath.read(body(saved), "$");
        assertThat(recipient).containsOnlyKeys("id", "accountNumber", "maskedName", "nickname")
                .containsEntry("accountNumber", BOB_ACCOUNT)
                .containsEntry("maskedName", "N. V. An")
                .containsEntry("nickname", "Anh An");
        String list = body(list(alice, ""));
        assertThat(JsonPath.<List<Map<String, Object>>>read(list, "$.items")).containsExactly(recipient);
        assertThat(list).doesNotContain("Nguyễn", "bob@example.com");
    }

    @Test
    void list_isSortedByNicknameAndPaged() throws Exception {
        save(alice, BOB_ACCOUNT, "minh");
        save(alice, BOB_ACCOUNT_2, "Anh");
        save(alice, ALICE_ACCOUNT, "Toi");

        assertThat(nicknames(list(alice, ""))).containsExactly("Anh", "minh", "Toi");
        MockHttpServletResponse second = list(alice, "?page=1&size=2");
        assertThat(nicknames(second)).containsExactly("Toi");
        assertThat(JsonPath.<Integer>read(body(second), "$.totalItems")).isEqualTo(3);
        assertThat(JsonPath.<Integer>read(body(second), "$.totalPages")).isEqualTo(2);
    }

    @ParameterizedTest
    @ValueSource(strings = {"?page=-1", "?size=0", "?size=101", "?page=a"})
    void list_badPaging(String query) throws Exception {
        assertError(list(alice, query), 400, "VALIDATION_ERROR");
    }

    @Test
    void eachCustomerSeesOnlyTheirOwnRecipients() throws Exception {
        save(alice, BOB_ACCOUNT, "Anh An");

        assertThat(nicknames(list(bob, ""))).isEmpty();
        // Cung mot tai khoan van luu duoc o danh ba cua khach khac
        assertThat(save(bob, BOB_ACCOUNT, "Cua toi").getStatus()).isEqualTo(201);
        assertThat(nicknames(list(alice, ""))).containsExactly("Anh An");
    }

    @Test
    void save_sameAccountTwice() throws Exception {
        save(alice, BOB_ACCOUNT, "Anh An");

        assertError(save(alice, BOB_ACCOUNT, "Ten khac"), 409, "RECIPIENT_EXISTS");
        assertThat(nicknames(list(alice, ""))).containsExactly("Anh An");
    }

    @Test
    void save_unknownAccount() throws Exception {
        assertError(save(alice, "9999999999", "Ai do"), 404, "DESTINATION_ACCOUNT_NOT_FOUND");
        assertThat(count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"accountNumber\":\"9000000002\"}", "{\"nickname\":\"An\"}",
            "{\"accountNumber\":\"9000000002\",\"nickname\":\"   \"}",
            "{\"accountNumber\":\"900\",\"nickname\":\"An\"}"})
    void save_invalidBody(String json) throws Exception {
        assertError(send(post("/recipients").content(json), alice), 400, "VALIDATION_ERROR");
        assertThat(count()).isZero();
    }

    @Test
    void save_nicknameLengthLimit() throws Exception {
        assertError(save(alice, BOB_ACCOUNT, "ê".repeat(51)), 400, "VALIDATION_ERROR");
        assertThat(save(alice, BOB_ACCOUNT, "ê".repeat(50)).getStatus()).isEqualTo(201);
    }

    /** Khong co UNIQUE thi ca hai deu qua buoc kiem tra va deu duoc luu. */
    @RepeatedTest(10)
    void save_sameAccountAtTheSameTime_onlyOneWins() throws Exception {
        CyclicBarrier barrier = new CyclicBarrier(2);
        Callable<MockHttpServletResponse> task = () -> {
            barrier.await(10, TimeUnit.SECONDS);
            return save(alice, BOB_ACCOUNT, "Anh An");
        };
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<MockHttpServletResponse> first = pool.submit(task);
            Future<MockHttpServletResponse> second = pool.submit(task);
            List<MockHttpServletResponse> responses =
                    List.of(first.get(30, TimeUnit.SECONDS), second.get(30, TimeUnit.SECONDS));

            assertThat(responses).extracting(MockHttpServletResponse::getStatus).containsExactlyInAnyOrder(201, 409);
            for (MockHttpServletResponse response : responses) {
                if (response.getStatus() == 409) {
                    assertError(response, 409, "RECIPIENT_EXISTS");
                }
            }
        }
        assertThat(count()).isEqualTo(1);
    }

    /** Lop bao ve cuoi cung: ghi thang vao bang, khong qua buoc kiem tra cua Service. */
    @Test
    void databaseRejectsADuplicate() throws Exception {
        save(alice, BOB_ACCOUNT, "Anh An");

        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO saved_recipient (customer_id, account_id, nickname, created_at)
                SELECT customer_id, account_id, 'Ten khac', now() FROM saved_recipient
                """)).hasMessageContaining("uk_saved_recipient_customer_account");
    }

    @Test
    void delete_ownRecipient_thenItCanBeSavedAgain() throws Exception {
        long id = savedId(save(alice, BOB_ACCOUNT, "Anh An"));

        MockHttpServletResponse response = remove(alice, id);

        assertThat(response.getStatus()).isEqualTo(204);
        assertThat(body(response)).isEmpty();
        assertThat(count()).isZero();
        assertError(remove(alice, id), 404, "RECIPIENT_NOT_FOUND");
        assertThat(save(alice, BOB_ACCOUNT, "Ten moi").getStatus()).isEqualTo(201);
    }

    /** Cung loi voi truong hop khong ton tai, de khong do duoc danh ba cua nguoi khac. */
    @Test
    void delete_someoneElsesRecipient() throws Exception {
        long id = savedId(save(alice, BOB_ACCOUNT, "Anh An"));

        assertError(remove(bob, id), 404, "RECIPIENT_NOT_FOUND");
        assertThat(nicknames(list(alice, ""))).containsExactly("Anh An");
    }

    // ---------- Ham dung chung ----------

    private MockHttpServletResponse lookup(String number) throws Exception {
        return send(get("/recipients/lookup").param("accountNumber", number), alice);
    }

    private MockHttpServletResponse list(long user, String query) throws Exception {
        return send(get("/recipients" + query), user);
    }

    private MockHttpServletResponse save(long user, String number, String nickname) throws Exception {
        return send(post("/recipients").content("{\"accountNumber\":\"%s\",\"nickname\":\"%s\"}"
                .formatted(number, nickname)), user);
    }

    private MockHttpServletResponse remove(long user, long id) throws Exception {
        return send(delete("/recipients/" + id), user);
    }

    private MockHttpServletResponse send(MockHttpServletRequestBuilder request, long user) throws Exception {
        return mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON).characterEncoding("UTF-8")
                .header("Authorization", "Bearer " + jwtService.issue(user, UserRole.CUSTOMER, false)))
                .andReturn().getResponse();
    }

    private static String body(MockHttpServletResponse response) throws Exception {
        return response.getContentAsString(StandardCharsets.UTF_8);
    }

    private static List<String> nicknames(MockHttpServletResponse response) throws Exception {
        return JsonPath.read(body(response), "$.items[*].nickname");
    }

    private static long savedId(MockHttpServletResponse response) throws Exception {
        return JsonPath.<Number>read(body(response), "$.id").longValue();
    }

    private static void assertError(MockHttpServletResponse response, int status, String code) throws Exception {
        assertThat(response.getStatus()).isEqualTo(status);
        assertThat(JsonPath.<String>read(body(response), "$.errorCode")).isEqualTo(code);
    }

    private long count() {
        return jdbc.queryForObject("SELECT count(*) FROM saved_recipient", Long.class);
    }

    private long customer(String idNumber, String email, String fullName) {
        return jdbc.queryForObject("""
                INSERT INTO customer (full_name, date_of_birth, id_number, email, phone, created_at)
                VALUES (?, DATE '1990-01-01', ?, ?, '0900000000', now()) RETURNING id
                """, Long.class, fullName, idNumber, email);
    }

    private long user(String username, long customerId) {
        return jdbc.queryForObject("""
                INSERT INTO app_user (username, password_hash, role, customer_id, must_change_password)
                VALUES (?, 'x', 'CUSTOMER', ?, false) RETURNING id
                """, Long.class, username, customerId);
    }

    private void account(long customerId, String number) {
        jdbc.update("""
                INSERT INTO account (account_number, customer_id, balance, status, version, created_at)
                VALUES (?, ?, 0, 'ACTIVE', 0, now())
                """, number, customerId);
    }
}
