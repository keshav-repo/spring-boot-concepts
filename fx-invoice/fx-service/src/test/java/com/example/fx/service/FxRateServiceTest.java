package com.example.fx.service;

import com.example.fx.exception.UnsupportedCurrencyException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FxRateServiceTest {

    private final FxRateService service = new FxRateService();

    @Test
    void returnsRateForKnownCurrency() {
        assertThat(service.rateFor("USD")).isEqualTo(84.0);
        assertThat(service.rateFor("EUR")).isEqualTo(91.0);
        assertThat(service.rateFor("GBP")).isEqualTo(106.0);
    }

    @Test
    void ignoresCase() {
        assertThat(service.rateFor("usd")).isEqualTo(84.0);
    }

    @Test
    void rejectsUnknownCurrency() {
        assertThatThrownBy(() -> service.rateFor("jpy"))
                .isInstanceOf(UnsupportedCurrencyException.class)
                .hasMessage("Unsupported currency: JPY");
    }
}
