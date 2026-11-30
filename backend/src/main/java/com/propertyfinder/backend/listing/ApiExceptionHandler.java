package com.propertyfinder.backend.listing;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.Set;

/**
 * Centralizes the two exception types that represent an invalid search
 * request, so every validation failure on {@code /api/listings/search}
 * returns the same {status, error, message} shape (docs/spec.md §8). Scoped
 * deliberately narrow — no catch-all handler — so a real programming error
 * elsewhere is never accidentally reported to the client as a {@code 400}.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Set<String> NUMBER_PARAMETERS = Set.of("minPrice", "maxPrice", "targetBudget");
    private static final Set<String> INTEGER_PARAMETERS = Set.of("minBedrooms", "page", "pageSize");
    private static final String BAD_REQUEST_ERROR = "Bad Request";

    @ExceptionHandler(InvalidSearchParameterException.class)
    public ResponseEntity<ApiError> handleInvalidSearchParameter(InvalidSearchParameterException exception) {
        return ResponseEntity.badRequest().body(new ApiError(400, BAD_REQUEST_ERROR, exception.getMessage()));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> handleTypeMismatch(MethodArgumentTypeMismatchException exception) {
        String parameterName = exception.getName();
        return ResponseEntity.badRequest()
                .body(new ApiError(400, BAD_REQUEST_ERROR, invalidTypeMessage(parameterName)));
    }

    // Deliberately never includes the raw exception message or Java type names —
    // only a field-specific, client-facing description of what was wrong.
    private static String invalidTypeMessage(String parameterName) {
        if (NUMBER_PARAMETERS.contains(parameterName)) {
            return parameterName + " must be a valid number";
        }
        if (INTEGER_PARAMETERS.contains(parameterName)) {
            return parameterName + " must be a valid integer";
        }
        return parameterName + " is invalid";
    }
}
