package com.bookswap.repository;

import com.bookswap.entity.OrderEntity;
import com.bookswap.entity.User;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface OrderRepository extends JpaRepository<OrderEntity, UUID> {
    @EntityGraph(attributePaths = {"items", "items.listing", "buyer", "seller"})
    List<OrderEntity> findByBuyerOrderByOrderedAtDesc(User buyer);

    @EntityGraph(attributePaths = {"items", "items.listing", "buyer", "seller"})
    Optional<OrderEntity> findByRazorpayOrderId(String razorpayOrderId);
}
