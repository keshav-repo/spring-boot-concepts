package com.example.invoice.controller;

import java.math.BigDecimal;

import com.example.invoice.dto.InvoiceResponse;
import com.example.invoice.service.InvoiceService;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/invoice")
public class InvoiceController {

    private final InvoiceService service;

    public InvoiceController(InvoiceService service) {
        this.service = service;
    }

    @GetMapping
    public InvoiceResponse invoice(
            @RequestParam(defaultValue = "100.0") @Positive @Digits(integer = 12, fraction = 4) BigDecimal amount,
            @RequestParam(defaultValue = "USD")
            @Pattern(regexp = "[A-Za-z]{3}", message = "must be a 3-letter code") String currency) {
        return service.createInvoice(amount, currency);
    }
}
