package com.kds.minibank.controller;

import com.kds.minibank.dto.PageResponse;
import com.kds.minibank.dto.RecipientLookupResponse;
import com.kds.minibank.dto.RecipientResponse;
import com.kds.minibank.dto.SaveRecipientRequest;
import com.kds.minibank.service.RecipientService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Chi CUSTOMER goi duoc (SecurityConfig). */
@RestController
public class RecipientController {

    private final RecipientService recipientService;

    public RecipientController(RecipientService recipientService) {
        this.recipientService = recipientService;
    }

    @GetMapping("/recipients/lookup")
    public RecipientLookupResponse lookup(@RequestParam @Pattern(regexp = "[0-9]{10}") String accountNumber) {
        return recipientService.lookup(accountNumber);
    }

    @GetMapping("/recipients")
    public PageResponse<RecipientResponse> list(
            @RequestParam(defaultValue = "0") @Min(0) @Max(PageResponse.MAX_PAGE) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(PageResponse.MAX_SIZE) int size) {
        return recipientService.list(page, size);
    }

    @PostMapping("/recipients")
    @ResponseStatus(HttpStatus.CREATED)
    public RecipientResponse save(@Valid @RequestBody SaveRecipientRequest request) {
        return recipientService.save(request);
    }

    @DeleteMapping("/recipients/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        recipientService.delete(id);
    }
}
