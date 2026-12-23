package com.kds.minibank.controller;

import com.kds.minibank.dto.AccountResponse;
import com.kds.minibank.dto.ChangeAccountStatusRequest;
import com.kds.minibank.service.AccountStatusService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AccountStatusController {

    private final AccountStatusService accountStatusService;

    public AccountStatusController(AccountStatusService accountStatusService) {
        this.accountStatusService = accountStatusService;
    }

    @PatchMapping("/accounts/{id}")
    public AccountResponse changeStatus(@PathVariable long id,
            @Valid @RequestBody ChangeAccountStatusRequest request) {
        return accountStatusService.change(id, request);
    }
}
