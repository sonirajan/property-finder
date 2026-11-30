package com.propertyfinder.backend.listing;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Comparator;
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
    private final RelevanceScorer relevanceScorer;

    public ListingService(ListingDataLoader listingDataLoader, RelevanceScorer relevanceScorer) {
        this.listingDataLoader = listingDataLoader;
        this.relevanceScorer = relevanceScorer;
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

    /**
     * Ranks the listings matching {@code criteria} by relevance to
     * {@code targetBudget}. {@code targetBudget} is a ranking preference,
     * never an eligibility filter — it cannot remove a listing from the
     * result, only reorder it.
     *
     * <ul>
     *   <li>{@code targetBudget == null}: ranking is not applied. The
     *       original {@link #search} ordering is preserved and every
     *       {@link RankedListing#relevanceScore()} is {@code null}.</li>
     *   <li>{@code targetBudget <= 0}: rejected — the scoring formula
     *       divides by {@code targetBudget}, so a non-positive value has no
     *       usable result. Throws {@link IllegalArgumentException}; mapping
     *       this to an HTTP response is the controller's responsibility
     *       once the endpoint accepts this parameter.</li>
     *   <li>otherwise: every match is scored and sorted by relevance score
     *       descending (full precision), then by {@code listedDate}
     *       descending, {@code source} ascending, {@code id} ascending for
     *       deterministic ties. The full-precision score is returned
     *       unrounded — rounding for display is the frontend's
     *       responsibility, not this service's.</li>
     * </ul>
     */
    public List<RankedListing> rank(ListingSearchCriteria criteria, BigDecimal targetBudget) {
        List<Listing> matches = search(criteria);

        if (targetBudget == null) {
            return matches.stream()
                    .map(listing -> new RankedListing(listing, null))
                    .toList();
        }

        if (targetBudget.signum() <= 0) {
            throw new IllegalArgumentException("targetBudget must be greater than zero");
        }

        return matches.stream()
                .map(listing -> new Scored(listing, relevanceScorer.score(listing, targetBudget)))
                .sorted(Comparator
                        .comparingDouble(Scored::relevanceScore).reversed()
                        .thenComparing(Comparator
                                .comparing((Scored scored) -> scored.listing().listedDate())
                                .reversed())
                        .thenComparing(scored -> scored.listing().source())
                        .thenComparing(scored -> scored.listing().id()))
                .map(scored -> new RankedListing(scored.listing(), scored.relevanceScore()))
                .toList();
    }

    /**
     * Slices the fully filtered and ranked (or unranked) result set into one
     * page. Pagination is applied strictly after {@link #rank}, never
     * before it — {@code items} is always a contiguous slice of the
     * complete, already-ordered list, so relevance ordering is never
     * disturbed by paging.
     *
     * @throws IllegalArgumentException if {@code page} or {@code pageSize} is less than 1
     */
    public PagedListingResponse searchPage(ListingSearchCriteria criteria, BigDecimal targetBudget,
                                            int page, int pageSize) {
        if (page < 1 || pageSize < 1) {
            throw new IllegalArgumentException("page and pageSize must be at least 1");
        }

        List<RankedListing> all = rank(criteria, targetBudget);
        int totalItems = all.size();
        int totalPages = totalItems == 0 ? 0 : 1 + (totalItems - 1) / pageSize;

        // long avoids int overflow for a large page * pageSize combination.
        long fromIndex = (long) (page - 1) * pageSize;
        List<RankedListing> items = fromIndex >= totalItems
                ? List.of()
                : all.subList((int) fromIndex, (int) Math.min(fromIndex + pageSize, totalItems));

        return new PagedListingResponse(items, page, pageSize, totalItems, totalPages);
    }

    private record Scored(Listing listing, double relevanceScore) {
    }
}
