package com.kds.minibank;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.kds.minibank.dto.AccountResponse;
import com.kds.minibank.dto.CustomerResponse;
import com.kds.minibank.dto.PageResponse;
import com.kds.minibank.entity.Account;
import com.kds.minibank.entity.AccountStatus;
import com.kds.minibank.entity.Customer;
import com.kds.minibank.exception.BusinessException;
import com.kds.minibank.exception.ErrorCode;
import com.kds.minibank.repository.AccountRepository;
import com.kds.minibank.repository.CustomerRepository;
import com.kds.minibank.service.AccountService;
import com.kds.minibank.service.CustomerService;
import java.text.Normalizer;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

/** UC-03 tren PostgreSQL that. Moi test tu rollback. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class CustomerLookupTest {

    @Autowired
    CustomerService customerService;

    @Autowired
    AccountService accountService;

    @Autowired
    CustomerRepository customerRepository;

    @Autowired
    AccountRepository accountRepository;

    private int sequence;

    @ParameterizedTest
    @ValueSource(strings = {"NGUYỄN", "nguyễn", "  Nguyễn  ", "ễn văn"})
    void search_ignoresCaseIncludingVietnameseLetters(String name) {
        customers("Nguyễn Văn A", "Trần Thị B");

        assertThat(names(customerService.search(name, 0, 20))).containsExactly("Nguyễn Văn A");
    }

    @ParameterizedTest
    @ValueSource(strings = {"nguyen", "NGUYEN VAN", "nguyen văn", "Nguyên", "en va"})
    void search_ignoresAccents(String name) {
        customers("Nguyễn Văn A", "Trần Thị B", "Nguyen Van C");

        assertThat(names(customerService.search(name, 0, 20))).containsExactly("Nguyễn Văn A", "Nguyen Van C");
    }

    @Test
    void search_treatsBothFormsOfDAsTheSameLetter() {
        customers("Đặng Hữu Đạt", "Dang Huu Dat");

        for (String name : List.of("dang", "ĐẶNG", "đat", "Đang Huu")) {
            assertThat(names(customerService.search(name, 0, 20))).containsExactly("Đặng Hữu Đạt", "Dang Huu Dat");
        }
    }

    /** Hai kieu dat dau, va chu voi dau go thanh hai ky tu Unicode rieng (NFD). */
    @Test
    void search_ignoresTonePlacementAndUnicodeForm() {
        customers("Lê Hòa", "Lê Hoà", Normalizer.normalize("Lê Hòa", Normalizer.Form.NFD));

        for (String name : List.of("hòa", "hoà", "hoa", Normalizer.normalize("Hoà", Normalizer.Form.NFD))) {
            assertThat(customerService.search(name, 0, 20).totalItems()).isEqualTo(3);
        }
    }

    @Test
    void search_treatsLikeWildcardsAsPlainText() {
        customers("Nguyen Van A", "100% B", "C_D");

        assertThat(names(customerService.search("%", 0, 20))).containsExactly("100% B");
        assertThat(names(customerService.search("_", 0, 20))).containsExactly("C_D");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    void search_withoutName_returnsEveryone(String name) {
        customers("A", "B");

        assertThat(names(customerService.search(name, 0, 20))).containsExactly("A", "B");
    }

    @Test
    void search_pagesHaveNoGapsOrDuplicates() {
        customers("An 1", "An 2", "An 3", "An 4", "An 5");

        PageResponse<CustomerResponse> first = customerService.search("an", 0, 2);

        assertThat(first.totalItems()).isEqualTo(5);
        assertThat(first.totalPages()).isEqualTo(3);
        assertThat(names(first)).containsExactly("An 1", "An 2");
        assertThat(names(customerService.search("an", 1, 2))).containsExactly("An 3", "An 4");
        assertThat(names(customerService.search("an", 2, 2))).containsExactly("An 5");
        assertThat(customerService.search("an", 3, 2).items()).isEmpty();
    }

    @Test
    void listAccounts_includesClosedAndExcludesOtherCustomers() {
        List<Customer> customers = customers("A", "B");
        account(customers.get(0), "9000000001", AccountStatus.ACTIVE);
        account(customers.get(1), "9000000002", AccountStatus.ACTIVE);
        account(customers.get(0), "9000000003", AccountStatus.CLOSED);

        PageResponse<AccountResponse> result = accountService.listByCustomer(customers.get(0).getId(), 0, 20);

        assertThat(result.items()).extracting(AccountResponse::accountNumber)
                .containsExactly("9000000001", "9000000003");
        assertThat(result.items()).extracting(AccountResponse::status)
                .containsExactly(AccountStatus.ACTIVE, AccountStatus.CLOSED);
    }

    @Test
    void listAccounts_customerWithoutAccounts_returnsEmptyPage() {
        long id = customers("A").get(0).getId();

        PageResponse<AccountResponse> result = accountService.listByCustomer(id, 0, 20);

        assertThat(result.items()).isEmpty();
        assertThat(result.totalItems()).isZero();
    }

    @Test
    void listAccounts_unknownCustomer_isRejected() {
        assertThatThrownBy(() -> accountService.listByCustomer(Long.MAX_VALUE, 0, 20))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.CUSTOMER_NOT_FOUND));
    }

    private List<Customer> customers(String... names) {
        return List.of(names).stream().map(name -> {
            sequence++;
            return customerRepository.saveAndFlush(new Customer(null, name, LocalDate.of(2000, 1, 1),
                    "00120000000" + sequence, "c" + sequence + "@example.com", "0900000001", Instant.now()));
        }).toList();
    }

    private void account(Customer customer, String number, AccountStatus status) {
        accountRepository.saveAndFlush(new Account(null, number, customer.getId(), 0L, status, Instant.now()));
    }

    private static List<String> names(PageResponse<CustomerResponse> page) {
        return page.items().stream().map(CustomerResponse::fullName).toList();
    }
}
