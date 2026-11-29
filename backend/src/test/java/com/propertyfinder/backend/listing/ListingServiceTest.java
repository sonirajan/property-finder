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
}
