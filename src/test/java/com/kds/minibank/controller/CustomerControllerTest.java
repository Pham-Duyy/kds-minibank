package com.kds.minibank.controller;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kds.minibank.dto.RegisterCustomerResponse;
import com.kds.minibank.exception.BusinessException;
import com.kds.minibank.exception.ErrorCode;
import com.kds.minibank.service.AccountService;
import com.kds.minibank.service.CustomerService;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(CustomerController.class)
@AutoConfigureMockMvc(addFilters = false)
class CustomerControllerTest {

    private static final String VALID = """
            {"fullName":"Nguyen Van A","dateOfBirth":"2000-01-01","idNumber":"001200000001",
             "email":"a@example.com","phone":"0900000001"}""";

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    CustomerService customerService;

    @MockitoBean
    AccountService accountService;

    @Test
    void register_valid_returns201WithTemporaryPassword() throws Exception {
        when(customerService.register(any())).thenReturn(new RegisterCustomerResponse(
                5L, "Nguyen Van A", LocalDate.of(2000, 1, 1), "001200000001", "a@example.com", "0900000001",
                Instant.parse("2026-12-22T02:00:00Z"), "a@example.com", "Tam123456789",
                Instant.parse("2026-12-23T02:00:00Z")));

        send(VALID)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.dateOfBirth").value("2000-01-01"))
                .andExpect(jsonPath("$.username").value("a@example.com"))
                .andExpect(jsonPath("$.temporaryPassword").value("Tam123456789"))
                .andExpect(jsonPath("$.temporaryPasswordExpiresAt").value("2026-12-23T02:00:00Z"));
    }

    @ParameterizedTest(name = "{0} = \"{2}\"")
    @CsvSource({
            "fullName,    Nguyen Van A,  ''",
            "fullName,    Nguyen Van A,  '   '",
            "dateOfBirth, 2000-01-01,    ''",
            "idNumber,    001200000001,  12345678901",
            "idNumber,    001200000001,  B12345678901",
            "email,       a@example.com, khong-phai-email",
            "phone,       0900000001,    1900000001",
            "phone,       0900000001,    090000000"
    })
    void register_invalidField_returns400ValidationError(String field, String valid, String invalid)
            throws Exception {
        send(VALID.replace("\"" + field + "\":\"" + valid + "\"", "\"" + field + "\":\"" + invalid + "\""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message", containsString(field)));
        verifyNoInteractions(customerService);
    }

    @Test
    void register_missingFields_listsAllOfThem() throws Exception {
        send("{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message")
                        .value("Du lieu khong hop le: dateOfBirth, email, fullName, idNumber, phone"));
    }

    @Test
    void register_impossibleDate_returnsValidationErrorNotInvalidJson() throws Exception {
        send(VALID.replace("2000-01-01", "2000-13-45"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }

    @Test
    void register_malformedJson_returnsInvalidJson() throws Exception {
        send("{\"fullName\":")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_JSON"));
    }

    @ParameterizedTest
    @CsvSource({"CUSTOMER_UNDERAGE, 400", "EMAIL_ALREADY_EXISTS, 409", "ID_NUMBER_ALREADY_EXISTS, 409"})
    void register_businessError_mapsToStatus(ErrorCode code, int expectedStatus) throws Exception {
        when(customerService.register(any())).thenThrow(new BusinessException(code, "loi"));

        send(VALID)
                .andExpect(status().is(expectedStatus))
                .andExpect(jsonPath("$.status").value(expectedStatus))
                .andExpect(jsonPath("$.errorCode").value(code.name()));
    }

    private ResultActions send(String body) throws Exception {
        return mockMvc.perform(post("/customers").contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
