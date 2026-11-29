package com.propertyfinder.backend.listing;

import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Centralizes the active-only eligibility rule. Any future status-related
 * filtering extends this class rather than scattering status checks
 * elsewhere in the application.
 */
@Service
public class ListingService {

    private static final String ACTIVE_STATUS = "active";

    private final ListingDataLoader listingDataLoader;

    public ListingService(ListingDataLoader listingDataLoader) {
        this.listingDataLoader = listingDataLoader;
    }

    public List<Listing> getActiveListings() {
        return listingDataLoader.findAll().stream()
                .filter(listing -> ACTIVE_STATUS.equals(listing.status()))
                .toList();
    }
}
