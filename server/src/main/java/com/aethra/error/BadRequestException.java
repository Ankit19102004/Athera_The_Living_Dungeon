package com.aethra.error;

import org.springframework.http.HttpStatus;

/** The request is wrong (400), e.g. a power the hero does not have. */
public class BadRequestException extends ApiException {
    public BadRequestException(String code, String message) { super(HttpStatus.BAD_REQUEST, code, message); }
}
