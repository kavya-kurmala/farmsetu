package com.farmsetu.repository;

import com.farmsetu.entity.Order;
import com.farmsetu.entity.enums.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {

    List<Order> findByBuyerIdOrderByCreatedAtDesc(Long buyerId);

    List<Order> findByFarmerIdOrderByCreatedAtDesc(Long farmerId);

    List<Order> findAllByOrderByCreatedAtDesc();

    List<Order> findByStatusOrderByCreatedAtDesc(OrderStatus status);

    /** Ownership-safe lookups: a buyer / farmer can only load orders that belong to them. */
    Optional<Order> findByIdAndBuyerId(Long id, Long buyerId);

    Optional<Order> findByIdAndFarmerId(Long id, Long farmerId);

    boolean existsByOrderNumber(String orderNumber);

    long countByBuyerId(Long buyerId);

    long countByFarmerId(Long farmerId);

    long countByBuyerIdAndStatus(Long buyerId, OrderStatus status);

    long countByStatus(OrderStatus status);
}
