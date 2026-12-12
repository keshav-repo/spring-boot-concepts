package com.example.fx.service;

import java.util.Locale;
import java.util.Map;

import com.example.fx.exception.UnsupportedCurrencyException;
import org.springframework.stereotype.Service;

@Service
public class FxRateService {

    /** INR per one unit of the foreign currency. */
    private static final Map<String, Double> RATES = Map.of(
            "USD", 84.0,
            "EUR", 91.0,
            "GBP", 106.0);

    public double rateFor(String currency) {
        String code = currency.toUpperCase(Locale.ROOT);
        Double rate = RATES.get(code);
        if (rate == null) {
            throw new UnsupportedCurrencyException(code);
        }
        return rate;
    }
}
