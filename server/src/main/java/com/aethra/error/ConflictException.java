package com.aethra.error;

import org.springframework.http.HttpStatus;

/** The request is valid but not allowed right now (409), e.g. a power on cooldown. */
public class ConflictException extends ApiException {
    public ConflictException(String code, String message) { super(HttpStatus.CONFLICT, code, message); }
}
