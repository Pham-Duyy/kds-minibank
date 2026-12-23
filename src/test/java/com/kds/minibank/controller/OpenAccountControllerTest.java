package com.kds.minibank.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kds.minibank.dto.AccountResponse;
import com.kds.minibank.dto.OpenAccountRequest;
import com.kds.minibank.entity.AccountStatus;
import com.kds.minibank.exception.BusinessException;
import com.kds.minibank.exception.ErrorCode;
import com.kds.minibank.service.AccountService;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(AccountController.class)
@AutoConfigureMockMvc(addFilters = false)
class OpenAccountControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    AccountService accountService;

    @Test
    void openAccount_returns201() throws Exception {
        when(accountService.openAccount(new OpenAccountRequest(7L))).thenReturn(new AccountResponse(
                9L, "1000000005", 7L, 0L, AccountStatus.ACTIVE, Instant.parse("2026-12-22T02:00:00Z")));

        send("{\"customerId\":7}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(9))
                .andExpect(jsonPath("$.accountNumber").value("1000000005"))
                .andExpect(jsonPath("$.customerId").value(7))
                .andExpect(jsonPath("$.balance").value(0))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"customerId\":null}", "{\"customerId\":\"abc\"}"})
    void openAccount_missingOrInvalidCustomerId_returns400(String body) throws Exception {
        send(body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
        verifyNoInteractions(accountService);
    }

    @ParameterizedTest
    @CsvSource({"CUSTOMER_NOT_FOUND, 404", "ACCOUNT_LIMIT_REACHED, 409"})
    void openAccount_businessError_mapsToStatus(ErrorCode code, int expectedStatus) throws Exception {
        when(accountService.openAccount(any())).thenThrow(new BusinessException(code, "loi"));

        send("{\"customerId\":7}")
                .andExpect(status().is(expectedStatus))
                .andExpect(jsonPath("$.errorCode").value(code.name()));
    }

    private ResultActions send(String body) throws Exception {
        return mockMvc.perform(post("/accounts").contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
