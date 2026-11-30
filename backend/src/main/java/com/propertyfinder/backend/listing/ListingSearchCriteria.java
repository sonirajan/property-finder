package com.propertyfinder.backend.listing;

import java.math.BigDecimal;

/**
 * Represents the optional search filters a caller may supply. {@code null}
 * for any field means that filter does not restrict the result set. The
 * compact constructor normalizes {@code city}/{@code keyword} so a blank or
 * whitespace-only value is treated the same as an absent one, no matter how
 * this record is constructed.
 */
public record ListingSearchCriteria(
        BigDecimal minPrice,
        BigDecimal maxPrice,
        Integer minBedrooms,
        String city,
        String keyword
) {
    public ListingSearchCriteria {
        city = normalize(city);
        keyword = normalize(keyword);

        if (minPrice != null && minPrice.signum() < 0) {
            throw new InvalidSearchParameterException("minPrice must not be negative");
        }
        if (maxPrice != null && maxPrice.signum() < 0) {
            throw new InvalidSearchParameterException("maxPrice must not be negative");
        }
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw new InvalidSearchParameterException("minPrice must be less than or equal to maxPrice");
        }
        if (minBedrooms != null && minBedrooms < 0) {
            throw new InvalidSearchParameterException("minBedrooms must not be negative");
        }
    }

    private static String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
