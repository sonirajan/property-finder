package com.propertyfinder.backend.listing;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

/**
 * Loads the full listings dataset from a classpath resource exactly once, at
 * construction time, and keeps it in memory for the rest of the application's
 * lifetime. Performs no filtering; callers that need only active listings go
 * through {@link ListingService} instead.
 */
@Component
public class ListingDataLoader {

    private final List<Listing> listings;

    public ListingDataLoader(ObjectMapper objectMapper,
                              @Value("classpath:listings.json") Resource listingsResource) {
        this.listings = load(objectMapper, listingsResource);
    }

    public List<Listing> findAll() {
        return listings;
    }

    private static List<Listing> load(ObjectMapper objectMapper, Resource resource) {
        if (!resource.exists()) {
            throw new IllegalStateException("Listings data file not found: " + resource);
        }
        try (InputStream in = resource.getInputStream()) {
            List<Listing> parsed = objectMapper.readValue(in, new TypeReference<List<Listing>>() {
            });
            return List.copyOf(parsed);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read listings data from " + resource, e);
        } catch (JacksonException e) {
            throw new IllegalStateException("Failed to parse listings data from " + resource, e);
        }
    }
}
