package com.kds.minibank.controller;

import com.kds.minibank.dto.TransferRequest;
import com.kds.minibank.dto.TransferResponse;
import com.kds.minibank.service.TransferService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TransferController {

    private final TransferService transferService;

    public TransferController(TransferService transferService) {
        this.transferService = transferService;
    }

    /** Thieu key thi Service tra IDEMPOTENCY_KEY_REQUIRED, nen o day required = false. */
    @PostMapping("/transfers")
    @ResponseStatus(HttpStatus.CREATED)
    public TransferResponse transfer(
            @RequestHeader(name = "Idempotency-Key", required = false) @Size(max = 64) String idempotencyKey,
            @Valid @RequestBody TransferRequest request) {
        return transferService.transfer(idempotencyKey, request);
    }
}
