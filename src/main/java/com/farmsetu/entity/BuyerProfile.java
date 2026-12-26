package com.farmsetu.entity;

import com.farmsetu.entity.enums.BuyerCategory;
import jakarta.persistence.*;

/** Extra details that only buyers have. One row per buyer user. */
@Entity
@Table(name = "buyer_profiles",
        uniqueConstraints = @UniqueConstraint(name = "uk_buyer_profiles_user", columnNames = "user_id"))
public class BuyerProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "buyer_category", nullable = false, length = 30)
    private BuyerCategory buyerCategory;

    /** Shop / hotel / company name (optional for individual buyers). */
    @Column(name = "business_name", length = 150)
    private String businessName;

    // ---- accessors ----

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public BuyerCategory getBuyerCategory() {
        return buyerCategory;
    }

    public void setBuyerCategory(BuyerCategory buyerCategory) {
        this.buyerCategory = buyerCategory;
    }

    public String getBusinessName() {
        return businessName;
    }

    public void setBusinessName(String businessName) {
        this.businessName = businessName;
    }
}
