package com.example.invoice.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

import com.example.invoice.client.FxClient;
import com.example.invoice.config.InvoiceProperties;
import com.example.invoice.dto.FxRateResponse;
import com.example.invoice.dto.InvoiceResponse;
import com.example.invoice.exception.FxUnavailableException;
import com.example.invoice.exception.UnsupportedCurrencyException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

@Service
public class InvoiceService {

    private static final Logger log = LoggerFactory.getLogger(InvoiceService.class);
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final FxClient fxClient;
    private final InvoiceProperties properties;
    private final HostInfo hostInfo;

    public InvoiceService(FxClient fxClient, InvoiceProperties properties, HostInfo hostInfo) {
        this.fxClient = fxClient;
        this.properties = properties;
        this.hostInfo = hostInfo;
    }

    public InvoiceResponse createInvoice(BigDecimal amount, String currency) {
        FxRateResponse fx = fetchRate(currency.toUpperCase(Locale.ROOT));
        log.info("Rate {}={} served by {}", fx.currency(), fx.rate(), fx.host());

        BigDecimal base = money(amount.multiply(BigDecimal.valueOf(fx.rate())));
        BigDecimal gst = money(base.multiply(properties.gstPercentage()).divide(HUNDRED));
        BigDecimal total = base.add(gst);

        return new InvoiceResponse(
                fx.currency(),
                amount.doubleValue(),
                fx.rate(),
                base.doubleValue(),
                properties.gstPercentage().doubleValue(),
                gst.doubleValue(),
                total.doubleValue(),
                hostInfo.hostname(),
                fx.host());
    }

    private FxRateResponse fetchRate(String currency) {
        try {
            return fxClient.getRate(currency);
        } catch (HttpClientErrorException.NotFound e) {
            throw new UnsupportedCurrencyException(currency);
        } catch (ResourceAccessException | HttpServerErrorException e) {
            throw new FxUnavailableException(e);
        }
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }
}
