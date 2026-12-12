package com.example.invoice.logging;

import java.io.IOException;
import java.net.URI;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.mock.http.client.MockClientHttpResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OutboundCallLoggingInterceptorTest {

    private final OutboundCallLoggingInterceptor interceptor = new OutboundCallLoggingInterceptor("fx-service");
    private final MockClientHttpRequest request =
            new MockClientHttpRequest(HttpMethod.GET, URI.create("http://fx/api/rate/USD"));

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    void passesRequestIdToTheCalledService() throws IOException {
        MDC.put(RequestLoggingFilter.MDC_KEY, "abc-123");

        interceptor.intercept(request, new byte[0],
                (req, body) -> new MockClientHttpResponse(new byte[0], HttpStatus.OK));

        assertThat(request.getHeaders().getFirst(RequestLoggingFilter.HEADER)).isEqualTo("abc-123");
    }

    @Test
    void rethrowsConnectionFailure() {
        assertThatThrownBy(() -> interceptor.intercept(request, new byte[0], (req, body) -> {
            throw new IOException("connection refused");
        })).isInstanceOf(IOException.class).hasMessage("connection refused");
    }
}
