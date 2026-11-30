package com.propertyfinder.backend.listing;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class RelevanceScorerTest {

    // Fixed "today" so recency scoring is deterministic regardless of when tests run.
    private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-09-15T00:00:00Z"), ZoneOffset.UTC);

    private final RelevanceScorer scorer = new RelevanceScorer(FIXED_CLOCK);

    @Test
    void priceAtTargetBudgetAndListedTodayScoresMaximum() {
        Listing listing = listingWith(new BigDecimal("500000"), "2026-09-15");

        double score = scorer.score(listing, new BigDecimal("500000"));

        assertThat(score).isCloseTo(100.0, within(0.001));
    }

    @Test
    void equalDistanceAboveAndBelowTargetBudgetProduceEqualScores() {
        BigDecimal targetBudget = new BigDecimal("500000");
        Listing below = listingWith(new BigDecimal("450000"), "2026-09-15");
        Listing above = listingWith(new BigDecimal("550000"), "2026-09-15");

        double belowScore = scorer.score(below, targetBudget);
        double aboveScore = scorer.score(above, targetBudget);

        assertThat(belowScore).isCloseTo(93.0, within(0.001));
        assertThat(aboveScore).isCloseTo(93.0, within(0.001));
    }

    @Test
    void increasingDistanceFromTargetBudgetProducesStrictlyDecreasingScores() {
        BigDecimal targetBudget = new BigDecimal("500000");
        double exactMatch = scorer.score(listingWith(new BigDecimal("500000"), "2026-09-15"), targetBudget);
        double closeBy = scorer.score(listingWith(new BigDecimal("400000"), "2026-09-15"), targetBudget);
        double farther = scorer.score(listingWith(new BigDecimal("300000"), "2026-09-15"), targetBudget);

        assertThat(exactMatch).isGreaterThan(closeBy);
        assertThat(closeBy).isGreaterThan(farther);
    }

    @Test
    void budgetScoreNeverGoesNegativeWhenPriceDifferenceMeetsOrExceedsTargetBudget() {
        BigDecimal targetBudget = new BigDecimal("500000");
        // Difference exactly equal to targetBudget -> budgetScore clamps to 0.
        double atBoundary = scorer.score(listingWith(new BigDecimal("1000000"), "2026-09-15"), targetBudget);
        // Difference greater than targetBudget -> would go negative without clamping.
        double beyondBoundary = scorer.score(listingWith(new BigDecimal("1100000"), "2026-09-15"), targetBudget);

        // Both have a clamped budgetScore of 0, so the only contribution is recency (100 here) * 0.30.
        assertThat(atBoundary).isCloseTo(30.0, within(0.001));
        assertThat(beyondBoundary).isCloseTo(30.0, within(0.001));
    }

    @Test
    void listingDatedTodayScoresHigherRecencyThanAnOlderListing() {
        BigDecimal targetBudget = new BigDecimal("500000");
        double today = scorer.score(listingWith(targetBudget, "2026-09-15"), targetBudget);
        double older = scorer.score(listingWith(targetBudget, "2026-08-16"), targetBudget);

        assertThat(today).isGreaterThan(older);
    }

    @Test
    void listingThirtyDaysOldScoresTheDocumentedFiftyRecencyPoints() {
        BigDecimal targetBudget = new BigDecimal("500000");

        // Price matches target exactly (budgetScore = 100), listed 30 days before the fixed "today".
        double score = scorer.score(listingWith(targetBudget, "2026-08-16"), targetBudget);

        // finalScore = 0.70 * 100 + 0.30 * 50 = 85.0
        assertThat(score).isCloseTo(85.0, within(0.001));
    }

    @Test
    void futureListedDateIsClampedToZeroDaysOldRatherThanExceedingMaximumRecency() {
        BigDecimal targetBudget = new BigDecimal("500000");

        double futureListing = scorer.score(listingWith(targetBudget, "2026-09-25"), targetBudget);
        double todayListing = scorer.score(listingWith(targetBudget, "2026-09-15"), targetBudget);

        // A future listedDate must not score any higher than being listed exactly today.
        assertThat(futureListing).isCloseTo(todayListing, within(0.001));
        assertThat(futureListing).isCloseTo(100.0, within(0.001));
    }

    @Test
    void combinedSeventyThirtyWeightingMatchesAWorkedExample() {
        // budgetScore = 80 (price differs from target by 20% of the target),
        // recencyScore = 50 (listed exactly 30 days before the fixed "today").
        // finalScore = 0.70 * 80 + 0.30 * 50 = 71.0
        BigDecimal targetBudget = new BigDecimal("500000");
        Listing listing = listingWith(new BigDecimal("400000"), "2026-08-16");

        double score = scorer.score(listing, targetBudget);

        assertThat(score).isCloseTo(71.0, within(0.001));
    }

    private static Listing listingWith(BigDecimal price, String listedDate) {
        return new Listing(
                "A1",
                "MLS_A",
                "123 Test St",
                "Testville",
                "VA",
                "00000",
                price,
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
