package com.aethra.error;

import com.aethra.engine.EngineException;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Turns every exception into a JSON error {"error","message"}:
 * 400 bad input, 404 missing hero/floor, 409 conflict (e.g. power on cooldown),
 * 500 engine or unexpected failure. Standard Spring MVC errors (bad JSON body, wrong
 * method, unknown URL...) keep their own status but get the same body shape.
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    /** Errors thrown on purpose by the game rules. */
    @ExceptionHandler(ApiException.class)
    ResponseEntity<Object> handleApi(ApiException e) {
        return body(e.getStatus(), e.getCode(), e.getMessage());
    }

    /** The C++ engine failed: HTTP 500 with a clear message. */
    @ExceptionHandler(EngineException.class)
    ResponseEntity<Object> handleEngine(EngineException e) {
        log.error("Combat engine failure: {}", e.getMessage(), e);
        return body(HttpStatus.INTERNAL_SERVER_ERROR, "ENGINE_FAILURE", e.getMessage());
    }

    /** Another request holds the hero row lock for too long. */
    @ExceptionHandler(PessimisticLockingFailureException.class)
    ResponseEntity<Object> handleLock(PessimisticLockingFailureException e) {
        return body(HttpStatus.CONFLICT, "HERO_BUSY", "Another action is already running for this hero. Try again.");
    }

    @ExceptionHandler(DataAccessException.class)
    ResponseEntity<Object> handleDatabase(DataAccessException e) {
        log.error("Database error", e);
        return body(HttpStatus.INTERNAL_SERVER_ERROR, "DATABASE_ERROR", "A database error occurred.");
    }

    /** Last resort: log it, never leak internals, never crash. */
    @ExceptionHandler(Exception.class)
    ResponseEntity<Object> handleAny(Exception e) {
        log.error("Unexpected error", e);
        return body(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "Unexpected server error.");
    }

    /** @Valid failures: list every wrong field. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map((FieldError f) -> f.getField() + ": " + f.getDefaultMessage())
                .sorted().collect(Collectors.joining("; "));
        return body(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message.isEmpty() ? "Invalid request" : message);
    }

    /** Every other standard Spring MVC error (unreadable JSON, wrong method, 404 URL...). */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object ignored,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String message = ex instanceof org.springframework.web.ErrorResponse er
                ? er.getBody().getDetail() : ex.getMessage();
        HttpStatus http = HttpStatus.resolve(status.value());
        String code = http != null ? http.name() : "ERROR";
        if (http == HttpStatus.BAD_REQUEST) code = "BAD_REQUEST";
        return body(status, code, message == null ? "Request failed" : message);
    }

    private static ResponseEntity<Object> body(HttpStatusCode status, String code, String message) {
        return ResponseEntity.status(status).body(new ApiErrorResponse(code, message));
    }
}
