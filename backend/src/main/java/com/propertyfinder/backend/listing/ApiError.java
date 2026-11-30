package com.propertyfinder.backend.listing;

/**
 * The consistent error-response body (docs/spec.md §8) for every validation
 * failure this API produces.
 */
public record ApiError(int status, String error, String message) {
}
