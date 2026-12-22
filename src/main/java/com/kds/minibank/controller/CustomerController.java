package com.kds.minibank.controller;

import com.kds.minibank.dto.AccountResponse;
import com.kds.minibank.dto.CustomerResponse;
import com.kds.minibank.dto.PageResponse;
import com.kds.minibank.dto.RegisterCustomerRequest;
import com.kds.minibank.dto.RegisterCustomerResponse;
import com.kds.minibank.service.AccountService;
import com.kds.minibank.service.CustomerService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CustomerController {

    /** Chan so trang qua lon lam tran vi tri bat dau (page * size) khi truy van. */
    private static final int MAX_PAGE = 1_000_000;
    private static final int MAX_SIZE = 100;

    private final CustomerService customerService;
    private final AccountService accountService;

    public CustomerController(CustomerService customerService, AccountService accountService) {
        this.customerService = customerService;
        this.accountService = accountService;
    }

    @PostMapping("/customers")
    @ResponseStatus(HttpStatus.CREATED)
    public RegisterCustomerResponse register(@Valid @RequestBody RegisterCustomerRequest request) {
        return customerService.register(request);
    }

    @GetMapping("/customers")
    public PageResponse<CustomerResponse> search(
            @RequestParam(required = false) @Size(max = 100) String name,
            @RequestParam(defaultValue = "0") @Min(0) @Max(MAX_PAGE) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(MAX_SIZE) int size) {
        return customerService.search(name, page, size);
    }

    @GetMapping("/customers/{id}/accounts")
    public PageResponse<AccountResponse> listAccounts(
            @PathVariable long id,
            @RequestParam(defaultValue = "0") @Min(0) @Max(MAX_PAGE) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(MAX_SIZE) int size) {
        return accountService.listByCustomer(id, page, size);
    }
}
