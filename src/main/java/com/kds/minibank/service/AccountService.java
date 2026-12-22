package com.kds.minibank.service;

import com.kds.minibank.dto.AccountResponse;
import com.kds.minibank.dto.OpenAccountRequest;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {

    private static final int MAX_OPEN_ACCOUNTS = 3;

    private final AccountRepository accountRepository;
    private final CustomerRepository customerRepository;
    private final Clock clock;

    public AccountService(AccountRepository accountRepository, CustomerRepository customerRepository, Clock clock) {
        this.accountRepository = accountRepository;
        this.customerRepository = customerRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public AccountResponse getAccount(long id) {
        return accountRepository.findById(id)
                .map(AccountResponse::from)
                .orElseThrow(() -> new AccountNotFoundException(id));
    }

    /** UC-04. Phai khoa khach hang TRUOC khi dem, neu khong hai yeu cau dong thoi se vuot BR-12. */
    @Transactional
    public AccountResponse openAccount(OpenAccountRequest request) {
        Customer customer = customerRepository.findByIdForUpdate(request.customerId())
                .orElseThrow(() -> new BusinessException(ErrorCode.CUSTOMER_NOT_FOUND,
                        "Khach hang khong ton tai: " + request.customerId()));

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
}
