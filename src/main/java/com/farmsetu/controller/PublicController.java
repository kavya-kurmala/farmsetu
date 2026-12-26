package com.farmsetu.controller;

import com.farmsetu.dto.CommonDtos.ContactRequest;
import com.farmsetu.dto.CommonDtos.MessageResponse;
import com.farmsetu.dto.ProductDtos.CategoryDto;
import com.farmsetu.dto.ProductDtos.FarmerPublicDto;
import com.farmsetu.dto.ProductDtos.ProductDto;
import com.farmsetu.dto.ReviewDtos.ReviewDto;
import com.farmsetu.service.ProductService;
import com.farmsetu.service.ReportService;
import com.farmsetu.service.ReviewService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

/** Endpoints anyone can call without logging in. */
@RestController
@RequestMapping("/api")
public class PublicController {

    private final ProductService products;
    private final ReviewService reviews;
    private final ReportService reportService;

    public PublicController(ProductService products, ReviewService reviews, ReportService reportService) {
        this.products = products;
        this.reviews = reviews;
        this.reportService = reportService;
    }

    @GetMapping("/products")
    public List<ProductDto> search(@RequestParam(required = false) String q,
                                   @RequestParam(required = false) Long categoryId,
                                   @RequestParam(required = false) BigDecimal minPrice,
                                   @RequestParam(required = false) BigDecimal maxPrice,
                                   @RequestParam(required = false) String state,
                                   @RequestParam(required = false) String district,
                                   @RequestParam(required = false) String pinCode,
                                   @RequestParam(required = false) String freshness,
                                   @RequestParam(required = false) Long farmerId,
                                   @RequestParam(required = false) Double lat,
                                   @RequestParam(required = false) Double lon,
                                   @RequestParam(required = false) Double radiusKm,
                                   @RequestParam(required = false) String sort) {
        return products.search(q, categoryId, minPrice, maxPrice, state, district, pinCode, freshness,
                farmerId, lat, lon, radiusKm, sort);
    }

    @GetMapping("/products/{id}")
    public ProductDto product(@PathVariable Long id,
                              @RequestParam(required = false) Double lat,
                              @RequestParam(required = false) Double lon) {
        return products.publicDetail(id, lat, lon);
    }

    @GetMapping("/products/{id}/reviews")
    public List<ReviewDto> productReviews(@PathVariable Long id) {
        return reviews.forProduct(id);
    }

    @GetMapping("/categories")
    public List<CategoryDto> categories() {
        return products.listCategories();
    }

    @GetMapping("/farmers/{id}")
    public FarmerPublicDto farmer(@PathVariable Long id) {
        return products.farmerPublic(id);
    }

    @GetMapping("/farmers/{id}/reviews")
    public List<ReviewDto> farmerReviews(@PathVariable Long id) {
        return reviews.forFarmer(id);
    }

    @PostMapping("/contact")
    @ResponseStatus(HttpStatus.CREATED)
    public MessageResponse contact(@Valid @RequestBody ContactRequest req) {
        reportService.contact(req);
        return new MessageResponse("Thank you! We have received your message.");
    }
}
