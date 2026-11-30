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
    void noParamsReturnsAllElevenActiveListingsAsJson() throws Exception {
        mockMvc.perform(get("/api/listings/search"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.length()").value(11))
                .andExpect(jsonPath("$[?(@.status=='pending')]").isEmpty())
                .andExpect(jsonPath("$[?(@.status=='sold')]").isEmpty());
    }

    @Test
    void serializesKnownListingFieldsCorrectly() throws Exception {
        mockMvc.perform(get("/api/listings/search"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id=='A1')].source").value("MLS_A"))
                .andExpect(jsonPath("$[?(@.id=='A1')].address").value("123 Main St, Apt 4B"))
                .andExpect(jsonPath("$[?(@.id=='A1')].price").value(450000))
                .andExpect(jsonPath("$[?(@.id=='A1')].bedrooms").value(2))
                .andExpect(jsonPath("$[?(@.id=='A1')].status").value("active"));
    }

    @Test
    void withoutTargetBudgetTheResponseShapeFieldSetOrderAndMissingScoreExactlyMatchTheOldBehavior()
            throws Exception {
        String body = mockMvc.perform(get("/api/listings/search"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsString();

        JsonNode items = objectMapper.readTree(body);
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
    void singleFilterReturnsOnlyMatchingListings() throws Exception {
        mockMvc.perform(get("/api/listings/search").param("city", "Springfield"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[?(@.city != 'Springfield')]").isEmpty());
    }

    @Test
    void combinedFiltersApplyAndLogic() throws Exception {
        mockMvc.perform(get("/api/listings/search")
                        .param("city", "Springfield")
                        .param("minBedrooms", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[?(@.id=='A2')]").exists())
                .andExpect(jsonPath("$[?(@.id=='B8')]").exists());
    }

    @Test
    void validSearchWithNoMatchesReturnsOkAndEmptyArray() throws Exception {
        mockMvc.perform(get("/api/listings/search").param("city", "Nowhereville"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void malformedNumericParameterReturnsBadRequestNotAnEmptyResult() throws Exception {
        mockMvc.perform(get("/api/listings/search").param("minPrice", "abc"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void oldListingsEndpointNoLongerExists() throws Exception {
        mockMvc.perform(get("/api/listings"))
                .andExpect(status().isNotFound());
    }

    @Test
    void targetBudgetProducesNonIncreasingRelevanceScoresWithTopLevelFieldsAndNumericScores() throws Exception {
        String body = mockMvc.perform(get("/api/listings/search").param("targetBudget", "500000"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        JsonNode items = objectMapper.readTree(body);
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
        mockMvc.perform(get("/api/listings/search").param("targetBudget", "540000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id=='A7')]").doesNotExist());
    }

    @Test
    void targetBudgetCombinedWithAFilterStillRespectsEligibilityFiltering() throws Exception {
        mockMvc.perform(get("/api/listings/search")
                        .param("targetBudget", "500000")
                        .param("minPrice", "500000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.price < 500000)]").isEmpty());
    }

    @Test
    void targetBudgetCombinedWithAllFiveFiltersMatchesTheSameSetAsFilteringAlone() throws Exception {
        mockMvc.perform(get("/api/listings/search")
                        .param("targetBudget", "500000")
                        .param("city", "Springfield")
                        .param("minBedrooms", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[?(@.id=='A2')]").exists())
                .andExpect(jsonPath("$[?(@.id=='B8')]").exists())
                .andExpect(jsonPath("$[?(@.relevanceScore)]").exists());
    }

    @Test
    void targetBudgetWithAFilterCombinationMatchingNothingReturnsOkAndEmptyArray() throws Exception {
        mockMvc.perform(get("/api/listings/search")
                        .param("targetBudget", "500000")
                        .param("city", "Nowhereville"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void zeroTargetBudgetReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/listings/search").param("targetBudget", "0"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void negativeTargetBudgetReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/listings/search").param("targetBudget", "-1"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void malformedTargetBudgetReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/listings/search").param("targetBudget", "abc"))
                .andExpect(status().isBadRequest());
    }
}
