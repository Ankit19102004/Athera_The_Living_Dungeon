package com.aethra.error;

import org.springframework.http.HttpStatus;

/** The hero cannot afford something (402). */
public class PaymentRequiredException extends ApiException {
    public PaymentRequiredException(String code, String message) { super(HttpStatus.PAYMENT_REQUIRED, code, message); }
}
