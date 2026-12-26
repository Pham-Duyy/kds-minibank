package com.kds.minibank.controller;

import com.kds.minibank.dto.OverviewResponse;
import com.kds.minibank.service.ReportService;
import jakarta.validation.constraints.Pattern;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Chi ADMIN goi duoc (SecurityConfig). */
@RestController
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/reports/overview")
    public OverviewResponse overview(@RequestParam(defaultValue = "7") @Pattern(regexp = "7|30") String days) {
        return reportService.overview(Integer.parseInt(days));
    }
}
