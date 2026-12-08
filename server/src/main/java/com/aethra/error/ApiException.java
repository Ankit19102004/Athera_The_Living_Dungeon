package com.aethra.error;

import org.springframework.http.HttpStatus;

/** Base class of the errors the game rules throw on purpose; carries the HTTP status and a short code. */
public abstract class ApiException extends RuntimeException {
    private final HttpStatus status;
    private final String code;

    protected ApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }
    public HttpStatus getStatus() { return status; }
    public String getCode() { return code; }
}
