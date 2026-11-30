package com.propertyfinder.backend.listing;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Computes relevance scores from budget fit and listing recency. Holds no
 * filtering, sorting, or HTTP concerns — see {@link ListingService#rank}.
 */
@Component
public class RelevanceScorer {

    private static final double BUDGET_WEIGHT = 0.70;
    private static final double RECENCY_WEIGHT = 0.30;
    private static final double RECENCY_DIVISOR_DAYS = 30.0;

    private final Clock clock;

    public RelevanceScorer(Clock clock) {
        this.clock = clock;
    }

    public double score(Listing listing, BigDecimal targetBudget) {
        return BUDGET_WEIGHT * budgetScore(listing.price(), targetBudget)
                + RECENCY_WEIGHT * recencyScore(listing.listedDate());
    }

    private static double budgetScore(BigDecimal price, BigDecimal targetBudget) {
        double difference = price.subtract(targetBudget).abs().doubleValue();
        return Math.max(0, 100 * (1 - difference / targetBudget.doubleValue()));
    }

    private double recencyScore(String listedDate) {
        LocalDate listed = LocalDate.parse(listedDate);
        LocalDate today = LocalDate.now(clock);
        long daysOld = Math.max(0, ChronoUnit.DAYS.between(listed, today));
        return 100.0 / (1 + daysOld / RECENCY_DIVISOR_DAYS);
    }
}
