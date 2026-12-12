package com.example.invoice.dto;

public record InvoiceResponse(
        String currency,
        double amount,
        double rate,
        double baseInr,
        double gstPercentage,
        double gstInr,
        double totalInr,
        String invoiceHost,
        String fxHost) {
}
