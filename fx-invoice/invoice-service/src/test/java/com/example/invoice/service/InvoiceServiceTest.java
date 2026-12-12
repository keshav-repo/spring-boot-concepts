package com.example.invoice.service;

import java.math.BigDecimal;

import com.example.invoice.client.FxClient;
import com.example.invoice.config.InvoiceProperties;
import com.example.invoice.dto.FxRateResponse;
import com.example.invoice.dto.InvoiceResponse;
import com.example.invoice.exception.FxUnavailableException;
import com.example.invoice.exception.UnsupportedCurrencyException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class InvoiceServiceTest {

    private final FxClient fxClient = mock(FxClient.class);
    private final InvoiceService service =
            new InvoiceService(fxClient, new InvoiceProperties(new BigDecimal("18.0")), new HostInfo());

    @Test
    void addsGstToConvertedAmount() {
        when(fxClient.getRate("USD")).thenReturn(new FxRateResponse("USD", 84.0, "fx-pod"));

        InvoiceResponse invoice = service.createInvoice(new BigDecimal("100"), "usd");

        assertThat(invoice.baseInr()).isEqualTo(8400.0);
        assertThat(invoice.gstInr()).isEqualTo(1512.0);
        assertThat(invoice.totalInr()).isEqualTo(9912.0);
        assertThat(invoice.fxHost()).isEqualTo("fx-pod");
    }

    @Test
    void roundsMoneyToTwoDecimals() {
        when(fxClient.getRate("EUR")).thenReturn(new FxRateResponse("EUR", 91.0, "fx-pod"));

        InvoiceResponse invoice = service.createInvoice(new BigDecimal("33.3333"), "EUR");

        assertThat(invoice.baseInr()).isEqualTo(3033.33);
        assertThat(invoice.gstInr()).isEqualTo(546.0);
        assertThat(invoice.totalInr()).isEqualTo(3579.33);
    }

    @Test
    void translatesFxNotFoundToUnsupportedCurrency() {
        when(fxClient.getRate("JPY")).thenThrow(HttpClientErrorException.create(
                HttpStatus.NOT_FOUND, "Not Found", HttpHeaders.EMPTY, new byte[0], null));

        assertThatThrownBy(() -> service.createInvoice(BigDecimal.ONE, "JPY"))
                .isInstanceOf(UnsupportedCurrencyException.class);
    }

    @Test
    void translatesConnectionFailureToFxUnavailable() {
        when(fxClient.getRate("USD")).thenThrow(new ResourceAccessException("connection refused"));

        assertThatThrownBy(() -> service.createInvoice(BigDecimal.ONE, "USD"))
                .isInstanceOf(FxUnavailableException.class);
    }
}
