package com.hunterexam.backend.exception;

/**
 * Thrown when a client sends requests faster than the configured limit,
 * e.g. sending more feedback than the daily limit allows.
 * GlobalExceptionHandler turns it into HTTP 429 Too Many Requests.
 */
public class TooManyRequestsException extends RuntimeException {

    public TooManyRequestsException(String message) {
        super(message);
    }
}
