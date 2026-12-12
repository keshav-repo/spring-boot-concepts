package com.example.fx.controller;

import java.util.Locale;

import com.example.fx.dto.FxRateResponse;
import com.example.fx.service.FxRateService;
import com.example.fx.service.HostInfo;
import jakarta.validation.constraints.Pattern;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/rate")
public class FxRateController {

    private final FxRateService service;
    private final HostInfo hostInfo;

    public FxRateController(FxRateService service, HostInfo hostInfo) {
        this.service = service;
        this.hostInfo = hostInfo;
    }

    @GetMapping("/{currency}")
    public FxRateResponse rate(
            @PathVariable @Pattern(regexp = "[A-Za-z]{3}", message = "must be a 3-letter code") String currency) {
        return new FxRateResponse(currency.toUpperCase(Locale.ROOT), service.rateFor(currency), hostInfo.hostname());
    }
}
