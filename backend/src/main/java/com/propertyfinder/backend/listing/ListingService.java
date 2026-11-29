package com.propertyfinder.backend.listing;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;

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

    public List<Listing> search(ListingSearchCriteria criteria) {
        return getActiveListings().stream()
                .filter(listing -> matches(listing, criteria))
                .toList();
    }

    private static boolean matches(Listing listing, ListingSearchCriteria criteria) {
        return matchesMinPrice(listing, criteria)
                && matchesMaxPrice(listing, criteria)
                && matchesMinBedrooms(listing, criteria)
                && matchesCity(listing, criteria)
                && matchesKeyword(listing, criteria);
    }

    private static boolean matchesMinPrice(Listing listing, ListingSearchCriteria criteria) {
        return criteria.minPrice() == null || listing.price().compareTo(criteria.minPrice()) >= 0;
    }

    private static boolean matchesMaxPrice(Listing listing, ListingSearchCriteria criteria) {
        return criteria.maxPrice() == null || listing.price().compareTo(criteria.maxPrice()) <= 0;
    }

    private static boolean matchesMinBedrooms(Listing listing, ListingSearchCriteria criteria) {
        return criteria.minBedrooms() == null || listing.bedrooms() >= criteria.minBedrooms();
    }

    private static boolean matchesCity(Listing listing, ListingSearchCriteria criteria) {
        return criteria.city() == null || listing.city().trim().equalsIgnoreCase(criteria.city());
    }

    private static boolean matchesKeyword(Listing listing, ListingSearchCriteria criteria) {
        return criteria.keyword() == null
                || listing.description().toLowerCase(Locale.ROOT)
                        .contains(criteria.keyword().toLowerCase(Locale.ROOT));
    }
}
