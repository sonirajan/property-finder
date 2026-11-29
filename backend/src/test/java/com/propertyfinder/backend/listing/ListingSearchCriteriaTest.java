package com.propertyfinder.backend.listing;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class ListingSearchCriteriaTest {

    @Test
    void nullCityAndKeywordRemainNull() {
        ListingSearchCriteria criteria = new ListingSearchCriteria(null, null, null, null, null);

        assertThat(criteria.city()).isNull();
        assertThat(criteria.keyword()).isNull();
    }

    @Test
    void emptyOrWhitespaceOnlyCityAndKeywordBecomeNull() {
        ListingSearchCriteria criteria = new ListingSearchCriteria(null, null, null, "   ", "");

        assertThat(criteria.city()).isNull();
        assertThat(criteria.keyword()).isNull();
    }

    @Test
    void nonEmptyCityAndKeywordAreTrimmed() {
        ListingSearchCriteria criteria = new ListingSearchCriteria(null, null, null, "  Springfield  ", "  fenced yard  ");

        assertThat(criteria.city()).isEqualTo("Springfield");
        assertThat(criteria.keyword()).isEqualTo("fenced yard");
    }

    @Test
    void numericFieldsPassThroughUnchangedIncludingNull() {
        BigDecimal minPrice = new BigDecimal("300000");
        BigDecimal maxPrice = new BigDecimal("600000");

        ListingSearchCriteria criteria = new ListingSearchCriteria(minPrice, maxPrice, 3, null, null);

        assertThat(criteria.minPrice()).isEqualTo(minPrice);
        assertThat(criteria.maxPrice()).isEqualTo(maxPrice);
        assertThat(criteria.minBedrooms()).isEqualTo(3);
    }

    @Test
    void normalizationAppliesRegardlessOfHowTheRecordIsConstructed() {
        // Direct canonical-constructor use (no factory method exists) must still normalize,
        // proving the compact constructor—not caller discipline—guarantees it.
        ListingSearchCriteria criteria = new ListingSearchCriteria(null, null, null, "\t\n ", "\t\n ");

        assertThat(criteria.city()).isNull();
        assertThat(criteria.keyword()).isNull();
    }
}
