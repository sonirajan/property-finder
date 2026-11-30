package com.propertyfinder.backend.listing;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves, against the real Spring-managed Jackson 3 {@link ObjectMapper}
 * (the same one the controller will use once this is exposed over HTTP),
 * that {@link RankedListing} serializes flat — the wrapped {@link Listing}'s
 * fields are siblings of {@code relevanceScore}, never nested under a
 * {@code "listing"} key — and that a {@code null} score is omitted from the
 * JSON entirely rather than serialized as {@code "relevanceScore": null}.
 */
@SpringBootTest
class RankedListingTest {

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void serializesListingFieldsAtTheTopLevelAlongsideARealRelevanceScore() {
        RankedListing ranked = new RankedListing(sampleListing(), 71.0);

        JsonNode json = objectMapper.readTree(objectMapper.writeValueAsString(ranked));

        assertThat(json.has("listing")).isFalse();
        assertThat(json.get("id").asString()).isEqualTo("A1");
        assertThat(json.get("source").asString()).isEqualTo("MLS_A");
        assertThat(json.get("address").asString()).isEqualTo("123 Main St");
        assertThat(json.get("price").asLong()).isEqualTo(450000L);
        assertThat(json.get("relevanceScore").asDouble()).isEqualTo(71.0);
    }

    @Test
    void omitsRelevanceScoreEntirelyWhenItIsNullSoTheShapeMatchesAPlainListingResponse() {
        RankedListing ranked = new RankedListing(sampleListing(), null);

        JsonNode json = objectMapper.readTree(objectMapper.writeValueAsString(ranked));

        assertThat(json.has("relevanceScore")).isFalse();
        assertThat(json.has("listing")).isFalse();
        assertThat(json.get("id").asString()).isEqualTo("A1");
    }

    private static Listing sampleListing() {
        return new Listing(
                "A1",
                "MLS_A",
                "123 Main St",
                "Springfield",
                "VA",
                "22150",
                new BigDecimal("450000"),
                2,
                1.5,
                980,
                38.7893,
                -77.1873,
                "2026-08-29",
                "active",
                "Bright condo"
        );
    }
}
