package com.propertyfinder.backend.listing;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
class ListingControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void returnsExactlyElevenActiveListingsAsJson() throws Exception {
        mockMvc.perform(get("/api/listings"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.length()").value(11))
                .andExpect(jsonPath("$[?(@.status=='pending')]").isEmpty())
                .andExpect(jsonPath("$[?(@.status=='sold')]").isEmpty());
    }

    @Test
    void serializesKnownListingFieldsCorrectly() throws Exception {
        mockMvc.perform(get("/api/listings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id=='A1')].source").value("MLS_A"))
                .andExpect(jsonPath("$[?(@.id=='A1')].address").value("123 Main St, Apt 4B"))
                .andExpect(jsonPath("$[?(@.id=='A1')].price").value(450000))
                .andExpect(jsonPath("$[?(@.id=='A1')].bedrooms").value(2))
                .andExpect(jsonPath("$[?(@.id=='A1')].status").value("active"));
    }
}
