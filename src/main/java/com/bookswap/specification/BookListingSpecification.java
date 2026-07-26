package com.bookswap.specification;

import com.bookswap.entity.BookListing;
import com.bookswap.enums.BookCondition;
import com.bookswap.enums.BookType;
import com.bookswap.enums.ListingStatus;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

public class BookListingSpecification {

    private BookListingSpecification() {
        // utility class
    }

    public static Specification<BookListing> withFilters(
            String search,
            String subject,
            BookCondition condition,
            BookType type,
            ListingStatus status) {

        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            // Full-text search across title, author, subject
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.toLowerCase() + "%";
                predicates.add(cb.or(
                    cb.like(cb.lower(root.get("title")), pattern),
                    cb.like(cb.lower(root.get("author")), pattern),
                    cb.like(cb.lower(root.get("subject")), pattern)
                ));
            }

            // Subject exact filter
            if (subject != null && !subject.isBlank()) {
                predicates.add(cb.equal(root.get("subject"), subject));
            }

            // Condition filter
            if (condition != null) {
                predicates.add(cb.equal(root.get("condition"), condition));
            }

            // Type filter
            if (type != null) {
                predicates.add(cb.equal(root.get("type"), type));
            }

            // Status filter (default ACTIVE)
            ListingStatus statusFilter = (status != null) ? status : ListingStatus.ACTIVE;
            predicates.add(cb.equal(root.get("status"), statusFilter));

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}

