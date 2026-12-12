package com.example.invoice.exception;

public class FxUnavailableException extends RuntimeException {

    public FxUnavailableException(Throwable cause) {
        super("Exchange rate service is unavailable", cause);
    }
}
