package com.propertyfinder.backend.listing;

import java.math.BigDecimal;

public record Listing(
        String id,
        String source,
        String address,
        String city,
        String state,
        String zip,
        BigDecimal price,
        Integer bedrooms,
        Double bathrooms,
        Integer sqft,
        Double latitude,
        Double longitude,
        String listedDate,
        String status,
        String description
) {
}
