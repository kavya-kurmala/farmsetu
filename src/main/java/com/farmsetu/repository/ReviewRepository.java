package com.farmsetu.repository;

import com.farmsetu.entity.Review;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    boolean existsByOrderItemId(Long orderItemId);

    List<Review> findByFarmerIdOrderByCreatedAtDesc(Long farmerId);

    List<Review> findByProductIdOrderByCreatedAtDesc(Long productId);

    /** Average rating (null when there are no reviews) - used to refresh stored averages. */
    @Query("select avg(r.rating) from Review r where r.farmer.id = :farmerId")
    Double averageRatingForFarmer(@Param("farmerId") Long farmerId);

    @Query("select avg(r.rating) from Review r where r.product.id = :productId")
    Double averageRatingForProduct(@Param("productId") Long productId);

    long countByFarmerId(Long farmerId);

    long countByProductId(Long productId);
}
