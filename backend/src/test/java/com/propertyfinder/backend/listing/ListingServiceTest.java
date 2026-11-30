package com.propertyfinder.backend.listing;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ListingServiceTest {

    @Mock
    private ListingDataLoader listingDataLoader;

    @Mock
    private RelevanceScorer relevanceScorer;

    @InjectMocks
    private ListingService listingService;

    @Test
    void returnsOnlyActiveListingsAndPreservesTheirSourceAndId() {
        Listing activeOne = listingWith("A1", "MLS_A", "active");
        Listing activeTwo = listingWith("B7", "MLS_B", "active");
        Listing pending = listingWith("A7", "MLS_A", "pending");
        Listing sold = listingWith("B10", "MLS_B", "sold");

        when(listingDataLoader.findAll()).thenReturn(List.of(activeOne, activeTwo, pending, sold));

        List<Listing> activeListings = listingService.getActiveListings();

        assertThat(activeListings).hasSize(2);
        assertThat(activeListings).allMatch(listing -> listing.status().equals("active"));
        assertThat(activeListings)
                .extracting(Listing::source, Listing::id)
                .containsExactlyInAnyOrder(
                        tuple("MLS_A", "A1"),
                        tuple("MLS_B", "B7"));
    }

    private static Listing listingWith(String id, String source, String status) {
        return new Listing(
                id,
                source,
                "123 Test St",
                "Testville",
                "VA",
                "00000",
                new BigDecimal("500000"),
                3,
                2.0,
                1500,
                38.0,
                -77.0,
                "2026-01-01",
                status,
                "Test description"
        );
    }

    @Test
    void minPriceFilterIsInclusiveOfTheBoundary() {
        Listing belowMin = searchableListing("A1", "active", "Springfield", "399999", 3, "desc");
        Listing atMin = searchableListing("A2", "active", "Springfield", "400000", 3, "desc");
        Listing aboveMin = searchableListing("A3", "active", "Springfield", "400001", 3, "desc");
        when(listingDataLoader.findAll()).thenReturn(List.of(belowMin, atMin, aboveMin));

        List<Listing> results = listingService.search(
                new ListingSearchCriteria(new BigDecimal("400000"), null, null, null, null));

        assertThat(results).extracting(Listing::id).containsExactlyInAnyOrder("A2", "A3");
    }

    @Test
    void maxPriceFilterIsInclusiveOfTheBoundary() {
        Listing belowMax = searchableListing("A1", "active", "Springfield", "399999", 3, "desc");
        Listing atMax = searchableListing("A2", "active", "Springfield", "400000", 3, "desc");
        Listing aboveMax = searchableListing("A3", "active", "Springfield", "400001", 3, "desc");
        when(listingDataLoader.findAll()).thenReturn(List.of(belowMax, atMax, aboveMax));

        List<Listing> results = listingService.search(
                new ListingSearchCriteria(null, new BigDecimal("400000"), null, null, null));

        assertThat(results).extracting(Listing::id).containsExactlyInAnyOrder("A1", "A2");
    }

    @Test
    void minBedroomsFilterIsInclusiveOfTheBoundary() {
        Listing belowMin = searchableListing("A1", "active", "Springfield", "500000", 2, "desc");
        Listing atMin = searchableListing("A2", "active", "Springfield", "500000", 3, "desc");
        Listing aboveMin = searchableListing("A3", "active", "Springfield", "500000", 4, "desc");
        when(listingDataLoader.findAll()).thenReturn(List.of(belowMin, atMin, aboveMin));

        List<Listing> results = listingService.search(new ListingSearchCriteria(null, null, 3, null, null));

        assertThat(results).extracting(Listing::id).containsExactlyInAnyOrder("A2", "A3");
    }

    @Test
    void cityFilterIsCaseInsensitiveAndTrimsBothTheQueryAndTheStoredCity() {
        Listing match = searchableListing("A1", "active", " Springfield ", "500000", 3, "desc");
        Listing noMatch = searchableListing("A2", "active", "Fairfax", "500000", 3, "desc");
        when(listingDataLoader.findAll()).thenReturn(List.of(match, noMatch));

        List<Listing> results = listingService.search(
                new ListingSearchCriteria(null, null, null, "  SPRINGFIELD  ", null));

        assertThat(results).extracting(Listing::id).containsExactly("A1");
    }

    @Test
    void keywordFilterIsCaseInsensitiveSubstringMatchAgainstDescriptionOnly() {
        Listing matchesDescription = searchableListing(
                "A1", "active", "Springfield", "500000", 3, "Bright condo with a FENCED yard nearby");
        Listing descriptionDoesNotMatch = searchableListing(
                "A2", "active", "Springfield", "500000", 3, "No special features");
        when(listingDataLoader.findAll()).thenReturn(List.of(matchesDescription, descriptionDoesNotMatch));

        List<Listing> results = listingService.search(
                new ListingSearchCriteria(null, null, null, null, "  Fenced Yard  "));

        assertThat(results).extracting(Listing::id).containsExactly("A1");
    }

    @Test
    void combinesMultipleFiltersWithAndLogic() {
        Listing matchesAll = searchableListing("A1", "active", "Springfield", "450000", 3, "fenced yard");
        Listing failsPrice = searchableListing("A2", "active", "Springfield", "100000", 3, "fenced yard");
        Listing failsCity = searchableListing("A3", "active", "Fairfax", "450000", 3, "fenced yard");
        when(listingDataLoader.findAll()).thenReturn(List.of(matchesAll, failsPrice, failsCity));

        List<Listing> results = listingService.search(new ListingSearchCriteria(
                new BigDecimal("400000"), new BigDecimal("500000"), 3, "Springfield", "fenced yard"));

        assertThat(results).extracting(Listing::id).containsExactly("A1");
    }

    @Test
    void noFiltersSuppliedReturnsTheSameResultAsGetActiveListings() {
        Listing active = searchableListing("A1", "active", "Springfield", "500000", 3, "desc");
        Listing pending = searchableListing("A2", "pending", "Springfield", "500000", 3, "desc");
        when(listingDataLoader.findAll()).thenReturn(List.of(active, pending));

        List<Listing> results = listingService.search(new ListingSearchCriteria(null, null, null, null, null));

        assertThat(results).containsExactly(active);
    }

    @Test
    void returnsAnEmptyListWhenNoListingMatchesTheCriteria() {
        Listing active = searchableListing("A1", "active", "Springfield", "500000", 3, "desc");
        when(listingDataLoader.findAll()).thenReturn(List.of(active));

        List<Listing> results = listingService.search(
                new ListingSearchCriteria(null, null, null, "Nowhere", null));

        assertThat(results).isEmpty();
    }

    @Test
    void pendingListingIsExcludedEvenWhenItWouldOtherwiseMatchAllFilters() {
        Listing pendingMatch = searchableListing("A1", "pending", "Springfield", "450000", 3, "fenced yard");
        Listing activeMatch = searchableListing("A2", "active", "Springfield", "450000", 3, "fenced yard");
        when(listingDataLoader.findAll()).thenReturn(List.of(pendingMatch, activeMatch));

        List<Listing> results = listingService.search(new ListingSearchCriteria(
                new BigDecimal("400000"), new BigDecimal("500000"), 3, "Springfield", "fenced yard"));

        assertThat(results).extracting(Listing::id).containsExactly("A2");
    }

    private static Listing searchableListing(String id, String status, String city, String price,
                                               int bedrooms, String description) {
        return new Listing(
                id,
                "MLS_A",
                "123 Test St",
                city,
                "VA",
                "00000",
                new BigDecimal(price),
                bedrooms,
                2.0,
                1500,
                38.0,
                -77.0,
                "2026-01-01",
                status,
                description
        );
    }

    @Test
    void rankWithNullTargetBudgetPreservesSearchOrderAndReturnsNullScores() {
        Listing first = rankableListing("A1", "MLS_A", "2026-01-01");
        Listing second = rankableListing("A2", "MLS_A", "2026-02-01");
        when(listingDataLoader.findAll()).thenReturn(List.of(first, second));

        List<RankedListing> results = listingService.rank(
                new ListingSearchCriteria(null, null, null, null, null), null);

        assertThat(results)
                .extracting(RankedListing::listing)
                .containsExactly(first, second);
        assertThat(results).extracting(RankedListing::relevanceScore).containsOnlyNulls();
    }

    @Test
    void rankRejectsAZeroTargetBudget() {
        when(listingDataLoader.findAll()).thenReturn(List.of(rankableListing("A1", "MLS_A", "2026-01-01")));

        assertThatThrownBy(() -> listingService.rank(
                new ListingSearchCriteria(null, null, null, null, null), BigDecimal.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rankRejectsANegativeTargetBudget() {
        when(listingDataLoader.findAll()).thenReturn(List.of(rankableListing("A1", "MLS_A", "2026-01-01")));

        assertThatThrownBy(() -> listingService.rank(
                new ListingSearchCriteria(null, null, null, null, null), new BigDecimal("-1")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rankSortsByRelevanceScoreDescending() {
        BigDecimal targetBudget = new BigDecimal("500000");
        Listing low = rankableListing("A1", "MLS_A", "2026-01-01");
        Listing high = rankableListing("A2", "MLS_A", "2026-01-01");
        Listing mid = rankableListing("A3", "MLS_A", "2026-01-01");
        when(listingDataLoader.findAll()).thenReturn(List.of(low, high, mid));
        when(relevanceScorer.score(eq(low), eq(targetBudget))).thenReturn(10.0);
        when(relevanceScorer.score(eq(high), eq(targetBudget))).thenReturn(90.0);
        when(relevanceScorer.score(eq(mid), eq(targetBudget))).thenReturn(50.0);

        List<RankedListing> results = listingService.rank(
                new ListingSearchCriteria(null, null, null, null, null), targetBudget);

        assertThat(results).extracting(ranked -> ranked.listing().id()).containsExactly("A2", "A3", "A1");
    }

    @Test
    void rankBreaksTiedScoresByListedDateDescendingThenSourceAscendingThenIdAscending() {
        BigDecimal targetBudget = new BigDecimal("500000");
        // All four score identically; only the documented tie-breakers distinguish their order.
        Listing olderDate = rankableListing("Z1", "MLS_Z", "2026-01-01");
        Listing newerDate = rankableListing("Z1", "MLS_Z", "2026-02-01");
        Listing sameDateSourceA = rankableListing("A2", "MLS_A", "2026-02-01");
        Listing sameDateSourceB = rankableListing("A1", "MLS_A", "2026-02-01");
        when(listingDataLoader.findAll())
                .thenReturn(List.of(olderDate, newerDate, sameDateSourceA, sameDateSourceB));
        when(relevanceScorer.score(org.mockito.ArgumentMatchers.any(), eq(targetBudget))).thenReturn(75.0);

        List<RankedListing> results = listingService.rank(
                new ListingSearchCriteria(null, null, null, null, null), targetBudget);

        // newerDate ties with the two MLS_A listings on listedDate (both 2026-02-01); source MLS_A < MLS_Z,
        // and within MLS_A, id "A1" < "A2". olderDate's earlier listedDate puts it last.
        assertThat(results)
                .extracting(ranked -> ranked.listing().source(), ranked -> ranked.listing().id())
                .containsExactly(
                        tuple("MLS_A", "A1"),
                        tuple("MLS_A", "A2"),
                        tuple("MLS_Z", "Z1"),
                        tuple("MLS_Z", "Z1"));
    }

    @Test
    void rankPreservesTheFullPrecisionScoreWithoutRounding() {
        // Rounding for display is the frontend's responsibility, not this service's — the API
        // (and anything sorting or comparing on relevanceScore) must receive the exact value
        // RelevanceScorer computed, not a value already truncated to 2 decimal places.
        BigDecimal targetBudget = new BigDecimal("500000");
        Listing listing = rankableListing("A1", "MLS_A", "2026-01-01");
        when(listingDataLoader.findAll()).thenReturn(List.of(listing));
        when(relevanceScorer.score(eq(listing), eq(targetBudget))).thenReturn(71.0041234);

        List<RankedListing> results = listingService.rank(
                new ListingSearchCriteria(null, null, null, null, null), targetBudget);

        assertThat(results).singleElement().extracting(RankedListing::relevanceScore).isEqualTo(71.0041234);
    }

    @Test
    void rankStillExcludesPendingListingsEvenWhenScoredHighest() {
        BigDecimal targetBudget = new BigDecimal("500000");
        Listing pending = new Listing("A7", "MLS_A", "123 Test St", "Springfield", "VA", "00000",
                targetBudget, 3, 2.0, 1500, 38.0, -77.0, "2026-01-01", "pending", "desc");
        Listing active = rankableListing("A1", "MLS_A", "2026-01-01");
        when(listingDataLoader.findAll()).thenReturn(List.of(pending, active));
        when(relevanceScorer.score(eq(active), eq(targetBudget))).thenReturn(50.0);

        List<RankedListing> results = listingService.rank(
                new ListingSearchCriteria(null, null, null, null, null), targetBudget);

        assertThat(results).extracting(ranked -> ranked.listing().id()).containsExactly("A1");
    }

    @Test
    void rankOfNoMatchingListingsReturnsAnEmptyList() {
        when(listingDataLoader.findAll()).thenReturn(List.of(rankableListing("A1", "MLS_A", "2026-01-01")));

        List<RankedListing> results = listingService.rank(
                new ListingSearchCriteria(null, null, null, "Nowhere", null), new BigDecimal("500000"));

        assertThat(results).isEmpty();
    }

    private static Listing rankableListing(String id, String source, String listedDate) {
        return new Listing(
                id,
                source,
                "123 Test St",
                "Springfield",
                "VA",
                "00000",
                new BigDecimal("500000"),
                3,
                2.0,
                1500,
                38.0,
                -77.0,
                listedDate,
                "active",
                "Test description"
        );
    }
}
