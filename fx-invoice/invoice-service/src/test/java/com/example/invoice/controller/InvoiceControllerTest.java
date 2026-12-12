package com.example.invoice.controller;

import java.math.BigDecimal;

import com.example.invoice.dto.InvoiceResponse;
import com.example.invoice.exception.FxUnavailableException;
import com.example.invoice.exception.UnsupportedCurrencyException;
import com.example.invoice.service.InvoiceService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.TestConstructor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(InvoiceController.class)
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
class InvoiceControllerTest {

    private final MockMvc mockMvc;

    @MockitoBean
    private InvoiceService service;

    InvoiceControllerTest(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    @Test
    void usesDefaultAmountAndCurrency() throws Exception {
        when(service.createInvoice(new BigDecimal("100.0"), "USD")).thenReturn(
                new InvoiceResponse("USD", 100, 84, 8400, 18, 1512, 9912, "invoice-pod", "fx-pod"));

        mockMvc.perform(get("/api/invoice"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalInr").value(9912.0))
                .andExpect(jsonPath("$.invoiceHost").value("invoice-pod"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "amount=-5", "amount=0", "amount=abc", "amount=Infinity", "amount=1e20", "currency=US1"})
    void invalidInputReturns400(String query) throws Exception {
        mockMvc.perform(get("/api/invoice?" + query))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unsupportedCurrencyReturns400() throws Exception {
        when(service.createInvoice(any(), any())).thenThrow(new UnsupportedCurrencyException("JPY"));

        mockMvc.perform(get("/api/invoice?currency=JPY"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Unsupported currency: JPY"));
    }

    @Test
    void fxFailureReturns503() throws Exception {
        when(service.createInvoice(any(), any())).thenThrow(new FxUnavailableException(new RuntimeException()));

        mockMvc.perform(get("/api/invoice"))
                .andExpect(status().isServiceUnavailable());
    }
}
