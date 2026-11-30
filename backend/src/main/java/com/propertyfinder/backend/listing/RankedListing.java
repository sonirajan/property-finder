package com.propertyfinder.backend.listing;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonUnwrapped;

/**
 * A {@link Listing} paired with its relevance score for a given search.
 * {@code relevanceScore} is {@code null} when no (or no usable) target
 * budget was supplied, and is omitted entirely from the serialized JSON in
 * that case via {@link JsonInclude}, so the response is byte-for-byte
 * identical to a plain {@code Listing} response when ranking isn't applied.
 * {@link JsonUnwrapped} flattens the wrapped listing's own fields into the
 * same JSON object {@code relevanceScore} sits in, rather than nesting them
 * under a {@code "listing"} key.
 */
public record RankedListing(
        @JsonUnwrapped Listing listing,
        @JsonInclude(JsonInclude.Include.NON_NULL) Double relevanceScore
) {
}
