package com.bookswap.repository;

import com.bookswap.entity.BookListing;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.domain.Specification;

public interface BookListingRepositoryCustom {

    /**
     * Returns a page of book listings sorted by savings percentage descending
     * (originalPrice - price) / originalPrice * 100.
     */
    Page<BookListing> findAllSortedBySavings(Specification<BookListing> spec, int page, int size);
}

