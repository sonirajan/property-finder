package com.propertyfinder.backend.listing;

import java.util.List;

/**
 * The paginated search response envelope (docs/spec.md §8): {@code items} is
 * one page's slice of the fully filtered, ranked (or unranked) result set —
 * pagination is applied after ranking, never before it.
 */
public record PagedListingResponse(
        List<RankedListing> items,
        int page,
        int pageSize,
        int totalItems,
        int totalPages
) {
}
