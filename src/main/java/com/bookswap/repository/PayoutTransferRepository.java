package com.bookswap.repository;

import com.bookswap.entity.OrderEntity;
import com.bookswap.entity.PayoutTransfer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface PayoutTransferRepository extends JpaRepository<PayoutTransfer, UUID> {
    Optional<PayoutTransfer> findByOrder(OrderEntity order);
}
