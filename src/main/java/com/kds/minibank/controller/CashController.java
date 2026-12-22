package com.kds.minibank.controller;

import com.kds.minibank.dto.CashRequest;
import com.kds.minibank.dto.CashResponse;
import com.kds.minibank.service.CashService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CashController {

    private final CashService cashService;

    public CashController(CashService cashService) {
        this.cashService = cashService;
    }

    /** Thieu key thi Service tra IDEMPOTENCY_KEY_REQUIRED, nen o day required = false. */
    @PostMapping("/accounts/{id}/deposits")
    @ResponseStatus(HttpStatus.CREATED)
    public CashResponse deposit(
            @PathVariable long id,
            @RequestHeader(name = "Idempotency-Key", required = false) @Size(max = 64) String idempotencyKey,
            @Valid @RequestBody CashRequest request) {
        return cashService.deposit(id, idempotencyKey, request);
    }

    @PostMapping("/accounts/{id}/withdrawals")
    @ResponseStatus(HttpStatus.CREATED)
    public CashResponse withdraw(
            @PathVariable long id,
            @RequestHeader(name = "Idempotency-Key", required = false) @Size(max = 64) String idempotencyKey,
            @Valid @RequestBody CashRequest request) {
        return cashService.withdraw(id, idempotencyKey, request);
    }
}
