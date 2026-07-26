package com.bookswap.repository;

import com.bookswap.entity.BookListing;
import com.bookswap.entity.User;
import com.bookswap.enums.ListingStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface BookListingRepository
        extends JpaRepository<BookListing, UUID>,
                JpaSpecificationExecutor<BookListing>,
                BookListingRepositoryCustom {

    List<BookListing> findBySellerOrderByCreatedAtDesc(User seller);

    Page<BookListing> findBySellerAndStatus(User seller, ListingStatus status, Pageable pageable);

    Page<BookListing> findBySellerIdAndStatus(UUID sellerId, ListingStatus status, Pageable pageable);
}
