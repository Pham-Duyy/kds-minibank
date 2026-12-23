package com.kds.minibank.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kds.minibank.dto.CustomerResponse;
import com.kds.minibank.dto.PageResponse;
import com.kds.minibank.exception.BusinessException;
import com.kds.minibank.exception.ErrorCode;
import com.kds.minibank.service.AccountService;
import com.kds.minibank.service.CustomerService;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(CustomerController.class)
@AutoConfigureMockMvc(addFilters = false)
class CustomerLookupControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    CustomerService customerService;

    @MockitoBean
    AccountService accountService;

    @Test
    void search_returnsPage() throws Exception {
        when(customerService.search("an", 1, 5)).thenReturn(new PageResponse<>(List.of(new CustomerResponse(
                7L, "Nguyen Van An", LocalDate.of(2000, 1, 1), "001200000001", "a@example.com", "0900000001",
                Instant.parse("2026-12-22T02:00:00Z"))), 1, 5, 6, 2));

        mockMvc.perform(get("/customers?name=an&page=1&size=5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(7))
                .andExpect(jsonPath("$.items[0].fullName").value("Nguyen Van An"))
                .andExpect(jsonPath("$.items[0].idNumber").value("001200000001"))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(5))
                .andExpect(jsonPath("$.totalItems").value(6))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    void defaults_arePage0Size20() throws Exception {
        mockMvc.perform(get("/customers")).andExpect(status().isOk());
        mockMvc.perform(get("/customers/7/accounts")).andExpect(status().isOk());

        verify(customerService).search(null, 0, 20);
        verify(accountService).listByCustomer(7L, 0, 20);
    }

    @ParameterizedTest
    @ValueSource(strings = {"page=-1", "page=2147483647", "size=0", "size=101", "size=abc"})
    void invalidPaging_returns400ValidationError(String query) throws Exception {
        for (String url : List.of("/customers?", "/customers/7/accounts?")) {
            mockMvc.perform(get(url + query))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
        }
        verifyNoInteractions(customerService, accountService);
    }

    @Test
    void listAccounts_unknownCustomer_returns404() throws Exception {
        when(accountService.listByCustomer(99L, 0, 20))
                .thenThrow(new BusinessException(ErrorCode.CUSTOMER_NOT_FOUND, "loi"));

        mockMvc.perform(get("/customers/99/accounts"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("CUSTOMER_NOT_FOUND"));
    }
}
