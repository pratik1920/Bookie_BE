package com.bookswap.repository;

import com.bookswap.entity.Review;
import com.bookswap.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ReviewRepository extends JpaRepository<Review, UUID> {

    Page<Review> findBySellerOrderByCreatedAtDesc(User seller, Pageable pageable);

    List<Review> findBySeller(User seller);

    @Query("SELECT AVG(r.rating) FROM Review r WHERE r.seller = :seller")
    Double findAverageRatingBySeller(@Param("seller") User seller);
}

