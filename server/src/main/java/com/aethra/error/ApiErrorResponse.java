package com.aethra.error;

/** Body of every error: {"error":"CODE","message":"explanation"}. */
public record ApiErrorResponse(String error, String message) {
}
