package com.farmsetu.config;

import com.farmsetu.entity.ProductCategory;
import com.farmsetu.repository.ProductCategoryRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Inserts the starting list of crop categories the first time the application runs against an
 * empty database. The shelf-life numbers are only typical defaults used to SUGGEST an expiry
 * date; the farmer can always enter a different expiry date for a specific harvest.
 * Admin-managed categories can be added later without touching this class.
 */
@Component
public class CategoryDataInitializer implements CommandLineRunner {

    private final ProductCategoryRepository categoryRepository;

    public CategoryDataInitializer(ProductCategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @Override
    public void run(String... args) {
        if (categoryRepository.count() > 0) {
            return;
        }
        Map<String, Integer> defaults = new LinkedHashMap<>();
        defaults.put("Leafy Vegetables", 3);
        defaults.put("Vegetables", 7);
        defaults.put("Fruits", 7);
        defaults.put("Root Vegetables & Tubers", 30);
        defaults.put("Grains & Cereals", 180);
        defaults.put("Pulses", 180);
        defaults.put("Spices", 180);

        defaults.forEach((name, days) -> {
            ProductCategory category = new ProductCategory();
            category.setName(name);
            category.setDefaultShelfLifeDays(days);
            categoryRepository.save(category);
        });
    }
}
