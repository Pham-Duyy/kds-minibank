package com.kds.minibank.service;

import com.kds.minibank.dto.AccountResponse;
import com.kds.minibank.dto.OpenAccountRequest;
import com.kds.minibank.dto.PageResponse;
import com.kds.minibank.entity.Account;
import com.kds.minibank.entity.AccountStatus;
import com.kds.minibank.entity.Customer;
import com.kds.minibank.exception.AccountNotFoundException;
import com.kds.minibank.exception.BusinessException;
import com.kds.minibank.exception.ErrorCode;
import com.kds.minibank.repository.AccountRepository;
import com.kds.minibank.repository.CustomerRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {

    private static final int MAX_OPEN_ACCOUNTS = 3;

    private final AccountRepository accountRepository;
    private final CustomerRepository customerRepository;
    private final AccountAccessGuard accessGuard;
    private final Clock clock;

    public AccountService(AccountRepository accountRepository, CustomerRepository customerRepository,
            AccountAccessGuard accessGuard, Clock clock) {
        this.accountRepository = accountRepository;
        this.customerRepository = customerRepository;
        this.accessGuard = accessGuard;
        this.clock = clock;
    }

    /** UC-05. */
    @Transactional(readOnly = true)
    public AccountResponse getAccount(long id) {
        accessGuard.requireReadable(id);
        return accountRepository.findById(id)
                .map(AccountResponse::from)
                .orElseThrow(() -> new AccountNotFoundException(id));
    }

    /** UC-04. Phai khoa khach hang TRUOC khi dem, neu khong hai yeu cau dong thoi se vuot BR-12. */
    @Transactional
    public AccountResponse openAccount(OpenAccountRequest request) {
        Customer customer = customerRepository.findByIdForUpdate(request.customerId())
                .orElseThrow(() -> customerNotFound(request.customerId()));

        // BR-12: LOCKED van tinh la chua dong
        if (accountRepository.countByCustomerIdAndStatusNot(customer.getId(), AccountStatus.CLOSED)
                >= MAX_OPEN_ACCOUNTS) {
            throw new BusinessException(ErrorCode.ACCOUNT_LIMIT_REACHED,
                    "Khach hang da co du " + MAX_OPEN_ACCOUNTS + " tai khoan chua dong");
        }

        String accountNumber = Long.toString(accountRepository.nextAccountNumber());
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        return AccountResponse.from(accountRepository.save(
                new Account(null, accountNumber, customer.getId(), 0L, AccountStatus.ACTIVE, now)));
    }

    /** UC-03: gom ca tai khoan da dong. */
    @Transactional(readOnly = true)
    public PageResponse<AccountResponse> listByCustomer(long customerId, int page, int size) {
        if (!customerRepository.existsById(customerId)) {
            throw customerNotFound(customerId);
        }
        return PageResponse.from(accountRepository.findByCustomerId(customerId,
                PageRequest.of(page, size, Sort.by("id"))), AccountResponse::from);
    }

    /** UC-19: khach lay tu token, nen khong xem duoc cua nguoi khac. Gom ca tai khoan khoa va da dong (Q5). */
    @Transactional(readOnly = true)
    public PageResponse<AccountResponse> listMine(int page, int size) {
        long customerId = accessGuard.restrictedToCustomer().orElseThrow(AccountAccessGuard::denied);
        return PageResponse.from(accountRepository.findByCustomerId(customerId,
                PageRequest.of(page, size, Sort.by("id"))), AccountResponse::from);
    }

    private static BusinessException customerNotFound(long customerId) {
        return new BusinessException(ErrorCode.CUSTOMER_NOT_FOUND, "Khach hang khong ton tai: " + customerId);
    }
}
