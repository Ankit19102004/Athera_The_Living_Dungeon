package com.aethra.error;

import org.springframework.http.HttpStatus;

/** Something does not exist (404): a hero or a floor. */
public class NotFoundException extends ApiException {
    public NotFoundException(String code, String message) { super(HttpStatus.NOT_FOUND, code, message); }
}
