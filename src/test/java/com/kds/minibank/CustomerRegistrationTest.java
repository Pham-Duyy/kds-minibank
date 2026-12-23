package com.kds.minibank;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import com.kds.minibank.entity.AppUser;
import com.kds.minibank.entity.UserRole;
import com.kds.minibank.repository.AppUserRepository;
import com.kds.minibank.repository.CustomerRepository;
import com.kds.minibank.service.JwtService;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

/** UC-02 tu HTTP toi PostgreSQL that. Khong dung @Transactional vi can commit that de test dong thoi. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class CustomerRegistrationTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtService jwtService;

    @Autowired
    CustomerRepository customerRepository;

    @Autowired
    AppUserRepository appUserRepository;

    @Autowired
    JdbcTemplate jdbc;

    @MockitoSpyBean
    PasswordEncoder passwordEncoder;

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM app_user");
        jdbc.update("DELETE FROM customer");
    }

    @Test
    void register_savesCustomerAndLogin() throws Exception {
        MockHttpServletResponse response = register("001200000001", "An@Example.com");

        assertThat(response.getStatus()).isEqualTo(201);
        String password = JsonPath.read(response.getContentAsString(), "$.temporaryPassword");
        AppUser user = appUserRepository.findByUsername("an@example.com").orElseThrow();
        assertThat(passwordEncoder.matches(password, user.getPasswordHash())).isTrue();
        assertThat(customerRepository.findById(user.getCustomerId())).get()
                .satisfies(c -> assertThat(c.getEmail()).isEqualTo("an@example.com"));
    }

    @Test
    void br09_concurrentSameEmail_oneCreatedOneConflict() throws Exception {
        assertOneWins("EMAIL_ALREADY_EXISTS",
                new String[] {"001200000001", "a@example.com"}, new String[] {"001200000002", "A@example.com"});
    }

    @Test
    void br09_concurrentSameIdNumber_oneCreatedOneConflict() throws Exception {
        assertOneWins("ID_NUMBER_ALREADY_EXISTS",
                new String[] {"001200000001", "a@example.com"}, new String[] {"001200000001", "b@example.com"});
    }

    @Test
    void emailAlreadyUsedAsStaffUsername_returns409AndRollsBackCustomer() throws Exception {
        jdbc.update("INSERT INTO app_user (username, password_hash, role, must_change_password) "
                + "VALUES ('a@example.com', 'x', 'TELLER', false)");

        MockHttpServletResponse response = register("001200000001", "a@example.com");

        assertThat(response.getStatus()).isEqualTo(409);
        assertThat(response.getContentAsString()).contains("EMAIL_ALREADY_EXISTS");
        assertThat(customerRepository.count()).isZero();
    }

    /** Giu ca hai yeu cau o buoc bam mat khau, tuc la da qua kiem tra trung, roi moi cho ghi. */
    private void assertOneWins(String errorCode, String[] first, String[] second) throws Exception {
        CyclicBarrier bothPassedChecks = new CyclicBarrier(2);
        doAnswer(invocation -> {
            bothPassedChecks.await(20, TimeUnit.SECONDS);
            return invocation.callRealMethod();
        }).when(passwordEncoder).encode(any());

        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<MockHttpServletResponse> a = pool.submit(() -> register(first[0], first[1]));
            Future<MockHttpServletResponse> b = pool.submit(() -> register(second[0], second[1]));
            List<MockHttpServletResponse> responses =
                    List.of(a.get(30, TimeUnit.SECONDS), b.get(30, TimeUnit.SECONDS));

            assertThat(responses).extracting(MockHttpServletResponse::getStatus)
                    .containsExactlyInAnyOrder(201, 409);
            for (MockHttpServletResponse r : responses) {
                if (r.getStatus() == 409) {
                    assertThat(r.getContentAsString()).contains(errorCode);
                }
            }
        }
        assertThat(customerRepository.count()).isEqualTo(1);
        assertThat(appUserRepository.count()).isEqualTo(1);
    }

    private MockHttpServletResponse register(String idNumber, String email) throws Exception {
        return mockMvc.perform(post("/customers").contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + jwtService.issue(1L, UserRole.TELLER, false)).content("""
                {"fullName":"Nguyen Van A","dateOfBirth":"2000-01-01","idNumber":"%s",
                 "email":"%s","phone":"0900000001"}""".formatted(idNumber, email))).andReturn().getResponse();
    }
}
