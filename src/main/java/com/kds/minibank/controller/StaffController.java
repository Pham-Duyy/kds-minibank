package com.kds.minibank.controller;

import com.kds.minibank.dto.ChangeStaffStatusRequest;
import com.kds.minibank.dto.CreateStaffRequest;
import com.kds.minibank.dto.CreateStaffResponse;
import com.kds.minibank.dto.PageResponse;
import com.kds.minibank.dto.ResetPasswordResponse;
import com.kds.minibank.dto.StaffResponse;
import com.kds.minibank.service.PasswordService;
import com.kds.minibank.service.StaffService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Chi ADMIN goi duoc (SecurityConfig). */
@RestController
public class StaffController {

    private final StaffService staffService;
    private final PasswordService passwordService;

    public StaffController(StaffService staffService, PasswordService passwordService) {
        this.staffService = staffService;
        this.passwordService = passwordService;
    }

    @PostMapping("/staff")
    @ResponseStatus(HttpStatus.CREATED)
    public CreateStaffResponse create(@Valid @RequestBody CreateStaffRequest request) {
        return staffService.create(request);
    }

    @GetMapping("/staff")
    public PageResponse<StaffResponse> list(
            @RequestParam(defaultValue = "0") @Min(0) @Max(PageResponse.MAX_PAGE) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(PageResponse.MAX_SIZE) int size) {
        return staffService.list(page, size);
    }

    @PatchMapping("/staff/{id}")
    public StaffResponse changeStatus(@PathVariable long id, @Valid @RequestBody ChangeStaffStatusRequest request) {
        return staffService.changeStatus(id, request);
    }

    @PostMapping("/staff/{id}/reset-password")
    public ResetPasswordResponse resetPassword(@PathVariable long id) {
        return passwordService.resetStaff(id);
    }
}
