package com.propertyfinder.backend.listing;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class ListingDataLoaderTest {

    @Autowired
    private ListingDataLoader listingDataLoader;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void loadsAllTwelveRecordsFromTheSuppliedDataset() {
        List<Listing> listings = listingDataLoader.findAll();

        assertThat(listings).hasSize(12);
    }

    @Test
    void deserializesEveryFieldOfAKnownRecordCorrectly() {
        Listing a1 = listingDataLoader.findAll().stream()
                .filter(listing -> listing.source().equals("MLS_A") && listing.id().equals("A1"))
                .findFirst()
                .orElseThrow();

        assertThat(a1.id()).isEqualTo("A1");
        assertThat(a1.source()).isEqualTo("MLS_A");
        assertThat(a1.address()).isEqualTo("123 Main St, Apt 4B");
        assertThat(a1.city()).isEqualTo("Springfield");
        assertThat(a1.state()).isEqualTo("VA");
        assertThat(a1.zip()).isEqualTo("22150");
        assertThat(a1.price()).isEqualByComparingTo(new BigDecimal("450000"));
        assertThat(a1.bedrooms()).isEqualTo(2);
        assertThat(a1.bathrooms()).isEqualTo(1.5);
        assertThat(a1.sqft()).isEqualTo(980);
        assertThat(a1.latitude()).isEqualTo(38.7893);
        assertThat(a1.longitude()).isEqualTo(-77.1873);
        assertThat(a1.listedDate()).isEqualTo("2026-08-29");
        assertThat(a1.status()).isEqualTo("active");
        assertThat(a1.description()).isEqualTo("Bright top-floor condo near shops and transit. Pet friendly.");
    }

    @Test
    void doesNotFilterByStatusSoThePendingRecordIsStillPresent() {
        boolean pendingRecordPresent = listingDataLoader.findAll().stream()
                .anyMatch(listing -> listing.source().equals("MLS_A")
                        && listing.id().equals("A7")
                        && listing.status().equals("pending"));

        assertThat(pendingRecordPresent).isTrue();
    }

    @Test
    void throwsAClearErrorWhenTheDatasetResourceIsMissing() {
        Resource missingResource = new ClassPathResource("does-not-exist-listings.json");

        assertThatThrownBy(() -> new ListingDataLoader(objectMapper, missingResource))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("does-not-exist-listings.json");
    }

    @Test
    void throwsAClearErrorWhenTheDatasetIsMalformedJson() {
        Resource malformedResource = new ByteArrayResource(
                "{ this is not valid json".getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> new ListingDataLoader(objectMapper, malformedResource))
                .isInstanceOf(IllegalStateException.class);
    }
}
