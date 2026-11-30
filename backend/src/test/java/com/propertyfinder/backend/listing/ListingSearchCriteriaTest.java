package com.propertyfinder.backend.listing;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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

    @Test
    void rejectsANegativeMinPrice() {
        assertThatThrownBy(() -> new ListingSearchCriteria(new BigDecimal("-1"), null, null, null, null))
                .isInstanceOf(InvalidSearchParameterException.class)
                .hasMessageContaining("minPrice");
    }

    @Test
    void rejectsANegativeMaxPrice() {
        assertThatThrownBy(() -> new ListingSearchCriteria(null, new BigDecimal("-1"), null, null, null))
                .isInstanceOf(InvalidSearchParameterException.class)
                .hasMessageContaining("maxPrice");
    }

    @Test
    void rejectsMinPriceGreaterThanMaxPrice() {
        assertThatThrownBy(() -> new ListingSearchCriteria(
                new BigDecimal("600000"), new BigDecimal("400000"), null, null, null))
                .isInstanceOf(InvalidSearchParameterException.class)
                .hasMessageContaining("minPrice")
                .hasMessageContaining("maxPrice");
    }

    @Test
    void allowsMinPriceEqualToMaxPrice() {
        BigDecimal same = new BigDecimal("500000");

        ListingSearchCriteria criteria = new ListingSearchCriteria(same, same, null, null, null);

        assertThat(criteria.minPrice()).isEqualTo(same);
        assertThat(criteria.maxPrice()).isEqualTo(same);
    }

    @Test
    void rejectsANegativeMinBedrooms() {
        assertThatThrownBy(() -> new ListingSearchCriteria(null, null, -1, null, null))
                .isInstanceOf(InvalidSearchParameterException.class)
                .hasMessageContaining("minBedrooms");
    }
}
