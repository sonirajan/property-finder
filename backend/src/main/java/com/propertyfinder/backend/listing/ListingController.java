package com.propertyfinder.backend.listing;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;

@RestController
public class ListingController {

    private final ListingService listingService;

    public ListingController(ListingService listingService) {
        this.listingService = listingService;
    }

    @GetMapping("/api/listings/search")
    public List<RankedListing> search(
            @RequestParam(name = "minPrice", required = false) BigDecimal minPrice,
            @RequestParam(name = "maxPrice", required = false) BigDecimal maxPrice,
            @RequestParam(name = "minBedrooms", required = false) Integer minBedrooms,
            @RequestParam(name = "city", required = false) String city,
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "targetBudget", required = false) BigDecimal targetBudget) {
        if (targetBudget != null && targetBudget.signum() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "targetBudget must be greater than zero");
        }
        ListingSearchCriteria criteria = new ListingSearchCriteria(minPrice, maxPrice, minBedrooms, city, keyword);
        return listingService.rank(criteria, targetBudget);
    }
}
