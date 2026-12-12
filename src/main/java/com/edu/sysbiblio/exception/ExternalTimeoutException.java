package com.edu.sysbiblio.exception;

public class ExternalTimeoutException extends RuntimeException {

    public ExternalTimeoutException(String message) {
        super(message);
    }

    public ExternalTimeoutException(String message, Throwable cause) {
        super(message, cause);
    }
}
