package com.example.invoice.config;

import java.math.BigDecimal;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("invoice")
public record InvoiceProperties(BigDecimal gstPercentage) {
}
