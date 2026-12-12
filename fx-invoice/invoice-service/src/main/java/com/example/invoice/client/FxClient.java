package com.example.invoice.client;

import com.example.invoice.dto.FxRateResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.service.annotation.GetExchange;

public interface FxClient {

    @GetExchange("/api/rate/{currency}")
    FxRateResponse getRate(@PathVariable String currency);
}
