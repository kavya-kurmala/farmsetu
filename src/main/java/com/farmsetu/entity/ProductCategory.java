package com.farmsetu.entity;

import jakarta.persistence.*;

/**
 * Crop category. Each category carries a typical shelf life (days) that is used to suggest an
 * expiry date; the farmer can always override it per harvest, because shelf life differs by crop,
 * variety and storage.
 */
@Entity
@Table(name = "product_categories",
        uniqueConstraints = @UniqueConstraint(name = "uk_product_categories_name", columnNames = "name"))
public class ProductCategory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 80)
    private String name;

    @Column(name = "default_shelf_life_days", nullable = false)
    private int defaultShelfLifeDays;

    // ---- accessors ----

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public int getDefaultShelfLifeDays() {
        return defaultShelfLifeDays;
    }

    public void setDefaultShelfLifeDays(int defaultShelfLifeDays) {
        this.defaultShelfLifeDays = defaultShelfLifeDays;
    }
}
