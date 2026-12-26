package com.farmsetu.repository;

import com.farmsetu.entity.Product;
import com.farmsetu.entity.enums.ProductStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

    List<Product> findByFarmerIdOrderByCreatedAtDesc(Long farmerId);

    long countByFarmerId(Long farmerId);

    long countByStatus(ProductStatus status);

    /** Ownership-safe lookup: a farmer can only load their own product. */
    Optional<Product> findByIdAndFarmerId(Long id, Long farmerId);

    /** Used by the freshness scheduler to find listings whose expiry date has passed. */
    List<Product> findByStatusAndExpiryDateBefore(ProductStatus status, LocalDate date);

    /**
     * Atomically takes {@code qty} out of stock.
     *
     * The check and the decrement happen in ONE SQL statement, so two buyers ordering the last
     * kilograms at the same moment cannot both succeed: the database serialises the updates and
     * the second one matches 0 rows. It also refuses unavailable or expired products.
     *
     * @return 1 if the stock was reserved, 0 if there was not enough stock / product not purchasable
     */
    @Transactional
    @Modifying(flushAutomatically = true)
    @Query("""
            update versioned Product p
               set p.availableQuantity = p.availableQuantity - :qty
             where p.id = :id
               and p.status = com.farmsetu.entity.enums.ProductStatus.AVAILABLE
               and p.availableQuantity >= :qty
               and p.expiryDate >= :today
            """)
    int reserveStock(@Param("id") Long id, @Param("qty") BigDecimal qty, @Param("today") LocalDate today);

    /** Puts stock back after a rejected or cancelled order. */
    @Transactional
    @Modifying(flushAutomatically = true)
    @Query("""
            update versioned Product p
               set p.availableQuantity = p.availableQuantity + :qty
             where p.id = :id
            """)
    int restoreStock(@Param("id") Long id, @Param("qty") BigDecimal qty);
}
