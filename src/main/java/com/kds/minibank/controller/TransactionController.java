package com.kds.minibank.controller;

import com.kds.minibank.dto.PageResponse;
import com.kds.minibank.dto.TransactionDetailResponse;
import com.kds.minibank.dto.TransactionHistoryItemResponse;
import com.kds.minibank.service.TransactionQueryService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import java.time.YearMonth;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TransactionController {

    private final TransactionQueryService transactionQueryService;

    public TransactionController(TransactionQueryService transactionQueryService) {
        this.transactionQueryService = transactionQueryService;
    }

    /** month nhan String de chi chap nhan dung YYYY-MM; YearMonth con nhan ca nam am, nam qua 4 chu so. */
    @GetMapping("/accounts/{id}/transactions")
    public PageResponse<TransactionHistoryItemResponse> history(
            @PathVariable long id,
            @RequestParam(required = false) @Pattern(regexp = "[0-9]{4}-(0[1-9]|1[0-2])") String month,
            @RequestParam(defaultValue = "0") @Min(0) @Max(PageResponse.MAX_PAGE) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(PageResponse.MAX_SIZE) int size) {
        return transactionQueryService.history(id, month == null ? null : YearMonth.parse(month), page, size);
    }

    @GetMapping("/transactions/{id}")
    public TransactionDetailResponse detail(@PathVariable long id) {
        return transactionQueryService.detail(id);
    }
}
