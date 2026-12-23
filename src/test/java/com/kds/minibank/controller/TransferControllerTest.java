package com.kds.minibank.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kds.minibank.dto.TransferRequest;
import com.kds.minibank.dto.TransferResponse;
import com.kds.minibank.entity.TransactionType;
import com.kds.minibank.exception.BusinessException;
import com.kds.minibank.exception.ErrorCode;
import com.kds.minibank.service.TransferService;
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

@WebMvcTest(TransferController.class)
@AutoConfigureMockMvc(addFilters = false)
class TransferControllerTest {

    private static final String VALID =
            "{\"fromAccountId\":1,\"toAccountNumber\":\"1000000002\",\"amount\":500,\"description\":\"an trua\"}";

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    TransferService service;

    @Test
    void validRequest_returns201WithSrsFields() throws Exception {
        when(service.transfer("k1", new TransferRequest(1L, "1000000002", 500L, "an trua")))
                .thenReturn(new TransferResponse(9L, TransactionType.TRANSFER, 1L, "1000000002", 500L, 1500L,
                        Instant.parse("2026-12-23T02:00:00Z")));

        mockMvc.perform(post("/transfers").header("Idempotency-Key", "k1")
                        .contentType(MediaType.APPLICATION_JSON).content(VALID))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(7))
                .andExpect(jsonPath("$.transactionId").value(9))
                .andExpect(jsonPath("$.type").value("TRANSFER"))
                .andExpect(jsonPath("$.fromAccountId").value(1))
                .andExpect(jsonPath("$.toAccountNumber").value("1000000002"))
                .andExpect(jsonPath("$.amount").value(500))
                .andExpect(jsonPath("$.balanceAfter").value(1500))
                .andExpect(jsonPath("$.createdAt").value("2026-12-23T02:00:00Z"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"toAccountNumber\":\"1000000002\",\"amount\":500}",
            "{\"fromAccountId\":1,\"amount\":500}",
            "{\"fromAccountId\":1,\"toAccountNumber\":\"1000000002\"}",
            "{\"fromAccountId\":1,\"toAccountNumber\":\"100000002\",\"amount\":500}",
            "{\"fromAccountId\":1,\"toAccountNumber\":\"10000000020\",\"amount\":500}",
            "{\"fromAccountId\":1,\"toAccountNumber\":\"100000000a\",\"amount\":500}",
            "{\"fromAccountId\":1,\"toAccountNumber\":\"\",\"amount\":500}",
            "{\"fromAccountId\":1,\"toAccountNumber\":\"1000000002\",\"amount\":1000.5}"
    })
    void invalidBody_returns400ValidationError(String body) throws Exception {
        mockMvc.perform(post("/transfers").header("Idempotency-Key", "k1")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @CsvSource({
            "SAME_ACCOUNT_TRANSFER, 400",
            "ACCOUNT_ACCESS_DENIED, 403",
            "DESTINATION_ACCOUNT_NOT_FOUND, 404",
            "DAILY_LIMIT_EXCEEDED, 409"
    })
    void businessErrors_mapToHttpStatus(ErrorCode code, int expected) throws Exception {
        when(service.transfer(any(), any())).thenThrow(new BusinessException(code, "x"));

        mockMvc.perform(post("/transfers").contentType(MediaType.APPLICATION_JSON).content(VALID))
                .andExpect(status().is(expected))
                .andExpect(jsonPath("$.errorCode").value(code.name()));
    }
}
