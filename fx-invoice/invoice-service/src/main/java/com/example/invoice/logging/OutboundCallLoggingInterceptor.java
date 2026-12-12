package com.example.invoice.logging;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;

/** Logs a call to another service and passes the current request id on to it. */
public class OutboundCallLoggingInterceptor implements ClientHttpRequestInterceptor {

    private static final Logger log = LoggerFactory.getLogger(OutboundCallLoggingInterceptor.class);

    private final String service;

    public OutboundCallLoggingInterceptor(String service) {
        this.service = service;
    }

    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body, ClientHttpRequestExecution execution)
            throws IOException {
        String requestId = MDC.get(RequestLoggingFilter.MDC_KEY);
        if (requestId != null) {
            request.getHeaders().set(RequestLoggingFilter.HEADER, requestId);
        }
        log.info("Calling {}: {} {}", service, request.getMethod(), request.getURI());
        long start = System.nanoTime();
        try {
            ClientHttpResponse response = execution.execute(request, body);
            log.info("Response from {}: status={} durationMs={}", service,
                    response.getStatusCode().value(), elapsedMs(start));
            return response;
        } catch (IOException e) {
            log.warn("Call to {} failed: {} durationMs={}", service, e.toString(), elapsedMs(start));
            throw e;
        }
    }

    private static long elapsedMs(long start) {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
    }
}
