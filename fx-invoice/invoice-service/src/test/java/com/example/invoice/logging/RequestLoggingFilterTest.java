package com.example.invoice.logging;

import java.io.IOException;

import jakarta.servlet.ServletException;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

class RequestLoggingFilterTest {

    private final RequestLoggingFilter filter = new RequestLoggingFilter();

    private String requestIdFor(String header) throws ServletException, IOException {
        var request = new MockHttpServletRequest("GET", "/api/test");
        if (header != null) {
            request.addHeader(RequestLoggingFilter.HEADER, header);
        }
        var response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        assertThat(MDC.get(RequestLoggingFilter.MDC_KEY)).isNull();
        return response.getHeader(RequestLoggingFilter.HEADER);
    }

    @Test
    void keepsCallersRequestId() throws Exception {
        assertThat(requestIdFor("abc-123")).isEqualTo("abc-123");
    }

    @Test
    void generatesRequestIdWhenMissing() throws Exception {
        assertThat(requestIdFor(null)).hasSize(36);
    }

    @Test
    void replacesUnsafeRequestId() throws Exception {
        assertThat(requestIdFor("bad\nid")).hasSize(36);
    }
}
