package com.kds.minibank.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kds.minibank.exception.BusinessException;
import com.kds.minibank.exception.ErrorCode;
import com.kds.minibank.service.TransactionQueryService;
import java.time.YearMonth;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(TransactionController.class)
@AutoConfigureMockMvc(addFilters = false)
class TransactionControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    TransactionQueryService service;

    @Test
    void history_passesMonthAndDefaults() throws Exception {
        mockMvc.perform(get("/accounts/7/transactions")).andExpect(status().isOk());
        mockMvc.perform(get("/accounts/7/transactions?month=2026-12&page=2&size=100")).andExpect(status().isOk());

        verify(service).history(7L, null, 0, 20);
        verify(service).history(7L, YearMonth.of(2026, 12), 2, 100);
    }

    @ParameterizedTest
    @ValueSource(strings = {"page=-1", "page=1000001", "page=abc", "size=0", "size=101", "size=abc",
            "month=abc", "month=2026-13", "month=2026-00", "month=2026-1", "month=2026-12-01", "month=-2026-12",
            "month="})
    void history_invalidParameter_returns400ValidationError(String query) throws Exception {
        mockMvc.perform(get("/accounts/7/transactions?" + query))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
        verifyNoInteractions(service);
    }

    @Test
    void detail_unknownTransaction_returns404() throws Exception {
        when(service.detail(9L)).thenThrow(new BusinessException(ErrorCode.TRANSACTION_NOT_FOUND, "x"));

        mockMvc.perform(get("/transactions/9"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("TRANSACTION_NOT_FOUND"));
    }

    @Test
    void detail_nonNumericId_returns400() throws Exception {
        mockMvc.perform(get("/transactions/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }
}
