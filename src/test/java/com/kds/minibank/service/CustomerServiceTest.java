package com.kds.minibank.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kds.minibank.dto.CustomerResponse;
import com.kds.minibank.dto.RegisterCustomerRequest;
import com.kds.minibank.dto.RegisterCustomerResponse;
import com.kds.minibank.entity.AppUser;
import com.kds.minibank.entity.Customer;
import com.kds.minibank.entity.UserRole;
import com.kds.minibank.exception.BusinessException;
import com.kds.minibank.exception.ErrorCode;
import com.kds.minibank.repository.AppUserRepository;
import com.kds.minibank.repository.CustomerRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class CustomerServiceTest {

    /** 00:30 ngay 22/12/2026 o Viet Nam, nhung van la 21/12 theo UTC. */
    private static final Instant NOW = Instant.parse("2026-12-21T17:30:00Z");
    private static final LocalDate ADULT = LocalDate.of(2000, 1, 1);

    @Mock
    CustomerRepository customerRepository;

    @Mock
    AppUserRepository appUserRepository;

    final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);

    CustomerService service;

    @BeforeEach
    void setUp() {
        service = new CustomerService(customerRepository, appUserRepository, passwordEncoder,
                new TemporaryPasswordGenerator(), Clock.fixed(NOW, ZoneOffset.UTC));
        lenient().when(customerRepository.save(any())).thenAnswer(i -> {
            Customer c = i.getArgument(0);
            return new Customer(5L, c.getFullName(), c.getDateOfBirth(), c.getIdNumber(),
                    c.getEmail(), c.getPhone(), c.getCreatedAt());
        });
        lenient().when(appUserRepository.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void uc03_get_returnsTheCustomer() {
        Customer customer = new Customer(5L, "Nguyễn Văn A", ADULT, "001200000001", "a@example.com",
                "0900000001", NOW);
        when(customerRepository.findById(5L)).thenReturn(Optional.of(customer));

        assertThat(service.get(5L)).isEqualTo(CustomerResponse.from(customer));
    }

    @Test
    void uc03_get_unknownCustomer_isNotFound() {
        when(customerRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(9L)).isInstanceOfSatisfying(BusinessException.class,
                e -> assertThat(e.getCode()).isEqualTo(ErrorCode.CUSTOMER_NOT_FOUND));
    }

    @Test
    void br19_createsLoginWithTemporaryPasswordValidFor24Hours() {
        RegisterCustomerResponse response = service.register(request(ADULT, "a@example.com"));

        AppUser user = savedUser();
        assertThat(user.getUsername()).isEqualTo("a@example.com");
        assertThat(user.getRole()).isEqualTo(UserRole.CUSTOMER);
        assertThat(user.getCustomerId()).isEqualTo(5L);
        assertThat(user.isMustChangePassword()).isTrue();
        assertThat(user.getTempPasswordExpiresAt()).isEqualTo(Instant.parse("2026-12-22T17:30:00Z"));
        assertThat(user.getPasswordHash()).isNotEqualTo(response.temporaryPassword());
        assertThat(passwordEncoder.matches(response.temporaryPassword(), user.getPasswordHash())).isTrue();
    }

    @Test
    void responseToString_doesNotExposeTemporaryPassword() {
        RegisterCustomerResponse response = service.register(request(ADULT, "a@example.com"));

        assertThat(response.toString()).doesNotContain(response.temporaryPassword());
    }

    @Test
    void br09_emailIsStoredInLowerCase() {
        RegisterCustomerResponse response = service.register(request(ADULT, "An@Example.COM"));

        verify(customerRepository).existsByEmail("an@example.com");
        assertThat(response.email()).isEqualTo("an@example.com");
        assertThat(savedUser().getUsername()).isEqualTo("an@example.com");
    }

    @Test
    void br10_exactly18TodayInVietnam_isAccepted() {
        // Theo UTC hom nay moi la 21/12, khach se bi tu choi nham neu tinh sai mui gio
        RegisterCustomerResponse response = service.register(request(LocalDate.of(2008, 12, 22), "a@example.com"));

        assertThat(response.id()).isEqualTo(5L);
    }

    @Test
    void br10_oneDayShortOf18_isRejected() {
        assertRejected(request(LocalDate.of(2008, 12, 23), "a@example.com"), ErrorCode.CUSTOMER_UNDERAGE);
    }

    @Test
    void br09_duplicateEmail_isRejected() {
        when(customerRepository.existsByEmail("a@example.com")).thenReturn(true);

        assertRejected(request(ADULT, "a@example.com"), ErrorCode.EMAIL_ALREADY_EXISTS);
    }

    @Test
    void br09_duplicateIdNumber_isRejected() {
        when(customerRepository.existsByIdNumber("001200000001")).thenReturn(true);

        assertRejected(request(ADULT, "a@example.com"), ErrorCode.ID_NUMBER_ALREADY_EXISTS);
    }

    private void assertRejected(RegisterCustomerRequest request, ErrorCode expected) {
        assertThatThrownBy(() -> service.register(request))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getCode()).isEqualTo(expected));
        verify(customerRepository, never()).save(any());
        verify(appUserRepository, never()).save(any());
    }

    private AppUser savedUser() {
        ArgumentCaptor<AppUser> captor = ArgumentCaptor.forClass(AppUser.class);
        verify(appUserRepository).save(captor.capture());
        return captor.getValue();
    }

    private static RegisterCustomerRequest request(LocalDate dateOfBirth, String email) {
        return new RegisterCustomerRequest("Nguyen Van A", dateOfBirth, "001200000001", email, "0900000001");
    }
}
