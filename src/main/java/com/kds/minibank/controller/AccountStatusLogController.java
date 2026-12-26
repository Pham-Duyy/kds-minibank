package com.kds.minibank.controller;

import com.kds.minibank.dto.AccountStatusLogResponse;
import com.kds.minibank.dto.PageResponse;
import com.kds.minibank.service.AccountStatusLogService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import java.time.YearMonth;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Chi ADMIN goi duoc (SecurityConfig). */
@RestController
public class AccountStatusLogController {

    private final AccountStatusLogService accountStatusLogService;

    public AccountStatusLogController(AccountStatusLogService accountStatusLogService) {
        this.accountStatusLogService = accountStatusLogService;
    }

    @GetMapping("/account-status-logs")
    public PageResponse<AccountStatusLogResponse> list(
            @RequestParam(required = false) @Pattern(regexp = "[0-9]{4}-(0[1-9]|1[0-2])") String month,
            @RequestParam(defaultValue = "0") @Min(0) @Max(PageResponse.MAX_PAGE) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(PageResponse.MAX_SIZE) int size) {
        return accountStatusLogService.list(month == null ? null : YearMonth.parse(month), page, size);
    }
}
