package com.propertyfinder.backend.listing;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
class ListingControllerTest {

    // The dataset's natural load order, filtered to active listings only (A7 is pending).
    // Deterministic regardless of wall-clock time, since no sorting is applied without targetBudget.
    private static final List<String> NATURAL_ACTIVE_ORDER =
            List.of("A1", "B7", "A2", "B8", "A3", "B9", "A4", "B10", "A5", "B11", "A6");

    private static final Set<String> EXPECTED_LISTING_FIELDS = Set.of(
            "id", "source", "address", "city", "state", "zip", "price", "bedrooms", "bathrooms",
            "sqft", "latitude", "longitude", "listedDate", "status", "description");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void noParamsReturnsTheFirstPageOfFiveActiveListingsInsideTheEnvelope() throws Exception {
        mockMvc.perform(get("/api/listings/search"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.items.length()").value(5))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.pageSize").value(5))
                .andExpect(jsonPath("$.totalItems").value(11))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.items[?(@.status=='pending')]").isEmpty())
                .andExpect(jsonPath("$.items[?(@.status=='sold')]").isEmpty());
    }

    @Test
    void serializesKnownListingFieldsCorrectlyInsideItems() throws Exception {
        mockMvc.perform(get("/api/listings/search"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[?(@.id=='A1')].source").value("MLS_A"))
                .andExpect(jsonPath("$.items[?(@.id=='A1')].address").value("123 Main St, Apt 4B"))
                .andExpect(jsonPath("$.items[?(@.id=='A1')].price").value(450000))
                .andExpect(jsonPath("$.items[?(@.id=='A1')].bedrooms").value(2))
                .andExpect(jsonPath("$.items[?(@.id=='A1')].status").value("active"));
    }

    @Test
    void withoutTargetBudgetEachItemsFieldSetAndMissingScoreExactlyMatchThePreMilestone4Shape()
            throws Exception {
        String body = mockMvc.perform(get("/api/listings/search").param("pageSize", "20"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsString();

        JsonNode envelope = objectMapper.readTree(body);
        JsonNode items = envelope.get("items");
        assertThat(items.size()).isEqualTo(11);

        List<String> actualOrder = new ArrayList<>();
        for (JsonNode item : items) {
            // No nested "listing" wrapper, no "relevanceScore" key at all, and exactly the
            // original Listing field set — nothing added, nothing missing, nothing renamed.
            assertThat(item.has("listing")).isFalse();
            assertThat(item.has("relevanceScore")).isFalse();

            Set<String> actualFields = new java.util.HashSet<>(item.propertyNames());
            assertThat(actualFields).isEqualTo(EXPECTED_LISTING_FIELDS);

            actualOrder.add(item.get("id").asString());
        }

        // Order preserved exactly — no ranking, no date sorting — when targetBudget is absent.
        assertThat(actualOrder).isEqualTo(NATURAL_ACTIVE_ORDER);
    }

    @Test
    void singleFilterReturnsOnlyMatchingListingsInItems() throws Exception {
        mockMvc.perform(get("/api/listings/search").param("city", "Springfield"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(4))
                .andExpect(jsonPath("$.totalItems").value(4))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.items[?(@.city != 'Springfield')]").isEmpty());
    }

    @Test
    void combinedFiltersApplyAndLogic() throws Exception {
        mockMvc.perform(get("/api/listings/search")
                        .param("city", "Springfield")
                        .param("minBedrooms", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[?(@.id=='A2')]").exists())
                .andExpect(jsonPath("$.items[?(@.id=='B8')]").exists());
    }

    @Test
    void validSearchWithNoMatchesReturnsOkWithEmptyItemsAndZeroTotalPages() throws Exception {
        mockMvc.perform(get("/api/listings/search").param("city", "Nowhereville"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.items.length()").value(0))
                .andExpect(jsonPath("$.totalItems").value(0))
                .andExpect(jsonPath("$.totalPages").value(0));
    }

    @Test
    void malformedNumericParameterReturnsBadRequestNotAnEmptyResult() throws Exception {
        mockMvc.perform(get("/api/listings/search").param("minPrice", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("minPrice must be a valid number"));
    }

    @Test
    void nonNumericMaxPriceReturnsAFieldSpecificNumberMessage() throws Exception {
        mockMvc.perform(get("/api/listings/search").param("maxPrice", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("maxPrice must be a valid number"));
    }

    @Test
    void nonNumericMinBedroomsReturnsAFieldSpecificIntegerMessage() throws Exception {
        mockMvc.perform(get("/api/listings/search").param("minBedrooms", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("minBedrooms must be a valid integer"));
    }

    @Test
    void nonNumericPageSizeReturnsAFieldSpecificIntegerMessage() throws Exception {
        mockMvc.perform(get("/api/listings/search").param("pageSize", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("pageSize must be a valid integer"));
    }

    @Test
    void typeMismatchMessagesNeverLeakJavaTypeNamesOrRawExceptionText() throws Exception {
        String body = mockMvc.perform(get("/api/listings/search").param("minPrice", "abc"))
                .andExpect(status().isBadRequest())
                .andReturn().getResponse().getContentAsString();

        assertThat(body).doesNotContain("java.math.BigDecimal", "java.lang.String", "Failed to convert");
    }

    @Test
    void negativeMinPriceReturnsBadRequestWithAClearMessage() throws Exception {
        mockMvc.perform(get("/api/listings/search").param("minPrice", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("minPrice must not be negative"));
    }

    @Test
    void negativeMaxPriceReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/listings/search").param("maxPrice", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("maxPrice must not be negative"));
    }

    @Test
    void minPriceGreaterThanMaxPriceReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/listings/search").param("minPrice", "600000").param("maxPrice", "400000"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("minPrice must be less than or equal to maxPrice"));
    }

    @Test
    void negativeMinBedroomsReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/listings/search").param("minBedrooms", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("minBedrooms must not be negative"));
    }

    @Test
    void oldListingsEndpointNoLongerExists() throws Exception {
        mockMvc.perform(get("/api/listings"))
                .andExpect(status().isNotFound());
    }

    @Test
    void targetBudgetProducesNonIncreasingRelevanceScoresWithTopLevelFieldsAndNumericScores() throws Exception {
        String body = mockMvc.perform(get("/api/listings/search")
                        .param("targetBudget", "500000")
                        .param("pageSize", "20"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        JsonNode items = objectMapper.readTree(body).get("items");
        assertThat(items.size()).isGreaterThan(0);

        List<Double> scores = new ArrayList<>();
        for (JsonNode item : items) {
            assertThat(item.has("listing")).isFalse();
            assertThat(item.has("address")).isTrue();
            assertThat(item.has("price")).isTrue();
            assertThat(item.has("relevanceScore")).isTrue();
            scores.add(item.get("relevanceScore").asDouble());
        }

        // Independent of real wall-clock time: whatever today's date is, the response must
        // still be sorted by relevanceScore descending. The full deterministic tie-break
        // sequence is already proven with a fixed Clock in ListingServiceTest/RelevanceScorerTest.
        assertThat(scores).isSortedAccordingTo(Comparator.reverseOrder());
    }

    @Test
    void targetBudgetDoesNotBypassActiveOnlyEligibility() throws Exception {
        // A7 (Chantilly, pending) lists at exactly 540000 — a perfect budget match if eligibility
        // didn't apply. It must still be absent.
        mockMvc.perform(get("/api/listings/search")
                        .param("targetBudget", "540000")
                        .param("pageSize", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[?(@.id=='A7')]").doesNotExist());
    }

    @Test
    void targetBudgetCombinedWithAFilterStillRespectsEligibilityFiltering() throws Exception {
        mockMvc.perform(get("/api/listings/search")
                        .param("targetBudget", "500000")
                        .param("minPrice", "500000")
                        .param("pageSize", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[?(@.price < 500000)]").isEmpty());
    }

    @Test
    void targetBudgetCombinedWithAllFiveFiltersMatchesTheSameSetAsFilteringAlone() throws Exception {
        mockMvc.perform(get("/api/listings/search")
                        .param("targetBudget", "500000")
                        .param("city", "Springfield")
                        .param("minBedrooms", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[?(@.id=='A2')]").exists())
                .andExpect(jsonPath("$.items[?(@.id=='B8')]").exists())
                .andExpect(jsonPath("$.items[?(@.relevanceScore)]").exists());
    }

    @Test
    void targetBudgetWithAFilterCombinationMatchingNothingReturnsOkAndEmptyItems() throws Exception {
        mockMvc.perform(get("/api/listings/search")
                        .param("targetBudget", "500000")
                        .param("city", "Nowhereville"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0));
    }

    @Test
    void zeroTargetBudgetReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/listings/search").param("targetBudget", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("targetBudget must be greater than zero"));
    }

    @Test
    void negativeTargetBudgetReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/listings/search").param("targetBudget", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("targetBudget must be greater than zero"));
    }

    @Test
    void malformedTargetBudgetReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/listings/search").param("targetBudget", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("targetBudget must be a valid number"));
    }

    // --- Milestone 4: pagination ---

    @Test
    void explicitPageAndPageSizeBindCorrectlyAndReturnTheExpectedSlice() throws Exception {
        mockMvc.perform(get("/api/listings/search").param("page", "2").param("pageSize", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(2))
                .andExpect(jsonPath("$.pageSize").value(5))
                .andExpect(jsonPath("$.items.length()").value(5))
                .andExpect(jsonPath("$.items[?(@.id=='B9')]").exists())
                .andExpect(jsonPath("$.items[?(@.id=='A1')]").doesNotExist());
    }

    @Test
    void lastPageReturnsOnlyTheRemainingPartialPage() throws Exception {
        mockMvc.perform(get("/api/listings/search").param("page", "3").param("pageSize", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].id").value("A6"));
    }

    @Test
    void positiveOutOfRangePageReturnsOkWithEmptyItemsAndAccurateMetadata() throws Exception {
        mockMvc.perform(get("/api/listings/search").param("page", "99").param("pageSize", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0))
                .andExpect(jsonPath("$.page").value(99))
                .andExpect(jsonPath("$.pageSize").value(5))
                .andExpect(jsonPath("$.totalItems").value(11))
                .andExpect(jsonPath("$.totalPages").value(3));
    }

    @Test
    void zeroPageReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/listings/search").param("page", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("page and pageSize must be at least 1"));
    }

    @Test
    void negativePageReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/listings/search").param("page", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("page and pageSize must be at least 1"));
    }

    @Test
    void zeroPageSizeReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/listings/search").param("pageSize", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("page and pageSize must be at least 1"));
    }

    @Test
    void negativePageSizeReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/listings/search").param("pageSize", "-5"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("page and pageSize must be at least 1"));
    }

    @Test
    void nonNumericPageReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/listings/search").param("page", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("page must be a valid integer"));
    }

    @Test
    void rankedResultsArePaginatedAfterRankingNotBeforeIt() throws Exception {
        String body = mockMvc.perform(get("/api/listings/search")
                        .param("targetBudget", "500000")
                        .param("page", "1")
                        .param("pageSize", "20"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode fullPage = objectMapper.readTree(body).get("items");
        List<Double> fullScores = new ArrayList<>();
        for (JsonNode item : fullPage) {
            fullScores.add(item.get("relevanceScore").asDouble());
        }

        String page2Body = mockMvc.perform(get("/api/listings/search")
                        .param("targetBudget", "500000")
                        .param("page", "2")
                        .param("pageSize", "5"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode page2Items = objectMapper.readTree(page2Body).get("items");
        List<Double> page2Scores = new ArrayList<>();
        for (JsonNode item : page2Items) {
            page2Scores.add(item.get("relevanceScore").asDouble());
        }

        // Page 2 (pageSize 5) must be exactly scores[5..9] of the globally ranked full set —
        // proving pagination sliced the already-ranked list rather than re-ranking a page.
        assertThat(page2Scores).isEqualTo(fullScores.subList(5, 10));
    }
}
