package com.example.fx.controller;

import com.example.fx.service.FxRateService;
import com.example.fx.service.HostInfo;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestConstructor;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(FxRateController.class)
@Import({FxRateService.class, HostInfo.class})
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
class FxRateControllerTest {

    private final MockMvc mockMvc;

    FxRateControllerTest(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    @Test
    void returnsRate() throws Exception {
        mockMvc.perform(get("/api/rate/usd"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currency").value("USD"))
                .andExpect(jsonPath("$.rate").value(84.0))
                .andExpect(jsonPath("$.host").isNotEmpty());
    }

    @Test
    void unknownCurrencyReturns404Problem() throws Exception {
        mockMvc.perform(get("/api/rate/JPY"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Unsupported currency: JPY"));
    }

    @Test
    void malformedCurrencyReturns400() throws Exception {
        mockMvc.perform(get("/api/rate/US1"))
                .andExpect(status().isBadRequest());
    }
}
