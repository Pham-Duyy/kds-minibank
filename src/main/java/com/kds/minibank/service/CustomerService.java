package com.kds.minibank.service;

import com.kds.minibank.dto.CustomerResponse;
import com.kds.minibank.dto.CustomerSearchRequest;
import com.kds.minibank.dto.PageResponse;
import com.kds.minibank.dto.RegisterCustomerRequest;
import com.kds.minibank.dto.RegisterCustomerResponse;
import com.kds.minibank.entity.AppUser;
import com.kds.minibank.entity.Customer;
import com.kds.minibank.exception.BusinessException;
import com.kds.minibank.exception.ErrorCode;
import com.kds.minibank.repository.AppUserRepository;
import com.kds.minibank.repository.CustomerRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final int MINIMUM_AGE = 18;

    private final CustomerRepository customerRepository;
    private final AppUserRepository appUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final TemporaryPasswordGenerator passwordGenerator;
    private final Clock clock;

    public CustomerService(CustomerRepository customerRepository, AppUserRepository appUserRepository,
            PasswordEncoder passwordEncoder, TemporaryPasswordGenerator passwordGenerator, Clock clock) {
        this.customerRepository = customerRepository;
        this.appUserRepository = appUserRepository;
        this.passwordEncoder = passwordEncoder;
        this.passwordGenerator = passwordGenerator;
        this.clock = clock;
    }

    /** UC-02: tao khach hang va tai khoan dang nhap trong cung mot transaction. */
    @Transactional
    public RegisterCustomerResponse register(RegisterCustomerRequest request) {
        // PostgreSQL luu toi micro giay; cat o day de response giong gia tri doc lai tu database
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        String email = request.email().toLowerCase(Locale.ROOT);

        requireAdult(request.dateOfBirth(), LocalDate.ofInstant(now, BUSINESS_ZONE));

        // BR-09. Hai yeu cau dong thoi co the cung qua buoc nay; khi do rang buoc UNIQUE chan yeu cau sau
        // va GlobalExceptionHandler doi thanh cung ma loi 409.
        if (customerRepository.existsByEmail(email)) {
            throw new BusinessException(ErrorCode.EMAIL_ALREADY_EXISTS, "Email da duoc su dung");
        }
        if (customerRepository.existsByIdNumber(request.idNumber())) {
            throw new BusinessException(ErrorCode.ID_NUMBER_ALREADY_EXISTS, "So giay to da duoc su dung");
        }

        String temporaryPassword = passwordGenerator.generate();
        String passwordHash = passwordEncoder.encode(temporaryPassword);
        Instant expiresAt = now.plus(TemporaryPasswordGenerator.TTL);

        Customer customer = customerRepository.save(new Customer(null, request.fullName().strip(),
                request.dateOfBirth(), request.idNumber(), email, request.phone(), now));
        AppUser user = appUserRepository.save(AppUser.forCustomer(customer, passwordHash, expiresAt));

        return RegisterCustomerResponse.of(customer, user.getUsername(), temporaryPassword, expiresAt);
    }

    /** UC-03: tim theo ten, khong phan biet hoa thuong va dau; khong co ten thi tra toan bo khach hang. */
    @Transactional(readOnly = true)
    public PageResponse<CustomerResponse> search(String name, int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("id"));
        Page<Customer> customers = name == null || name.isBlank()
                ? customerRepository.findAll(pageable)
                : customerRepository.findByFullNameSearchContaining(SearchText.normalize(name.strip()), pageable);
        return PageResponse.from(customers, CustomerResponse::from);
    }

    /** UC-03: tim chinh xac theo so tai khoan (ke ca da dong) hoac so giay to; co 0 hoac 1 khach. */
    @Transactional(readOnly = true)
    public PageResponse<CustomerResponse> searchByNumber(CustomerSearchRequest request) {
        Pageable single = PageRequest.of(0, 1);
        Page<Customer> customers = request.accountNumber() != null
                ? customerRepository.findByAccountNumber(request.accountNumber(), single)
                : customerRepository.findByIdNumber(request.idNumber(), single);
        return PageResponse.from(customers, CustomerResponse::from);
    }

    /** UC-03: xem mot khach hang. */
    @Transactional(readOnly = true)
    public CustomerResponse get(long id) {
        return customerRepository.findById(id).map(CustomerResponse::from)
                .orElseThrow(() -> new BusinessException(ErrorCode.CUSTOMER_NOT_FOUND,
                        "Khach hang khong ton tai: " + id));
    }

    /** BR-10. */
    private static void requireAdult(LocalDate dateOfBirth, LocalDate today) {
        if (dateOfBirth.isAfter(today.minusYears(MINIMUM_AGE))) {
            throw new BusinessException(ErrorCode.CUSTOMER_UNDERAGE, "Khach hang chua du 18 tuoi");
        }
    }
}
