package com.propertyfinder.backend.listing;

/**
 * Thrown exclusively for deliberate semantic search-parameter validation
 * failures (negative prices, {@code minPrice > maxPrice}, a non-positive
 * {@code targetBudget}, an out-of-range {@code page}/{@code pageSize}, and
 * so on). Kept distinct from generic {@link IllegalArgumentException} so
 * {@link ApiExceptionHandler} can map exactly this failure class to a
 * {@code 400} without risking an unrelated, accidental use of a generic
 * exception type elsewhere in the codebase being silently reported as a
 * client error.
 */
public class InvalidSearchParameterException extends RuntimeException {

    public InvalidSearchParameterException(String message) {
        super(message);
    }
}
