package com.bookswap.repository;

import com.bookswap.entity.BookListing;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.List;

public class BookListingRepositoryCustomImpl implements BookListingRepositoryCustom {

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public Page<BookListing> findAllSortedBySavings(Specification<BookListing> spec, int page, int size) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();

        // Main query
        CriteriaQuery<BookListing> query = cb.createQuery(BookListing.class);
        Root<BookListing> root = query.from(BookListing.class);
        root.fetch("seller", JoinType.LEFT);

        if (spec != null) {
            Predicate predicate = spec.toPredicate(root, query, cb);
            if (predicate != null) {
                query.where(predicate);
            }
        }

        // ORDER BY (originalPrice - price) / originalPrice DESC
        Expression<BigDecimal> originalPrice = root.get("originalPrice");
        Expression<BigDecimal> price = root.get("price");
        Expression<Number> diff = cb.diff(originalPrice, price);
        Expression<Number> savingsFraction = cb.quot(diff, originalPrice);
        query.orderBy(cb.desc(savingsFraction));
        query.distinct(true);

        List<BookListing> content = entityManager.createQuery(query)
            .setFirstResult(page * size)
            .setMaxResults(size)
            .getResultList();

        // Count query
        CriteriaQuery<Long> countQuery = cb.createQuery(Long.class);
        Root<BookListing> countRoot = countQuery.from(BookListing.class);
        countQuery.select(cb.count(countRoot));

        if (spec != null) {
            Predicate countPredicate = spec.toPredicate(countRoot, countQuery, cb);
            if (countPredicate != null) {
                countQuery.where(countPredicate);
            }
        }

        long total = entityManager.createQuery(countQuery).getSingleResult();

        return new PageImpl<>(content, PageRequest.of(page, size), total);
    }
}

