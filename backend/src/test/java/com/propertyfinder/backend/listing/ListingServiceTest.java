package com.propertyfinder.backend.listing;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ListingServiceTest {

    @Mock
    private ListingDataLoader listingDataLoader;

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
}
