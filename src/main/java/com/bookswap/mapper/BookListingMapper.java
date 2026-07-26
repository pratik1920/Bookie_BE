package com.bookswap.mapper;

import com.bookswap.dto.listing.BookListingResponse;
import com.bookswap.dto.review.ReviewResponse;
import com.bookswap.dto.seller.SellerResponse;
import com.bookswap.entity.BookListing;
import com.bookswap.entity.Review;
import com.bookswap.entity.User;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Component
public class BookListingMapper {

    public BookListingResponse toBookListingResponse(BookListing listing) {
        return BookListingResponse.builder()
            .id(listing.getId())
            .title(listing.getTitle())
            .author(listing.getAuthor())
            .subject(listing.getSubject())
            .type(listing.getType())
            .condition(listing.getCondition())
            .description(listing.getDescription())
            .price(listing.getPrice())
            .originalPrice(listing.getOriginalPrice())
            .savingsPercent(calculateSavingsPercent(listing.getOriginalPrice(), listing.getPrice()))
            .edition(listing.getEdition())
            .isbn(listing.getIsbn())
            .imageUrl(listing.getImageUrl())
            .pickupLocation(listing.getPickupLocation())
            .postedDate(listing.getPostedDate())
            .status(listing.getStatus())
            .viewCount(listing.getViewCount())
            .seller(toSellerResponse(listing.getSeller()))
            .build();
    }

    public SellerResponse toSellerResponse(User user) {
        return SellerResponse.builder()
            .id(user.getId())
            .name(user.getName())
            .email(user.getEmail())
            .initials(user.getInitials())
            .university(user.getUniversity())
            .rating(user.getRating())
            .totalSales(user.getTotalSales())
            .responseTime(user.getResponseTime())
            .responseRate(user.getResponseRate())
            .memberSince(user.getMemberSince())
            .address(user.getAddress())
            .upiId(user.getUpiId())
            .upiQrImageUrl(user.getUpiQrImageUrl())
            .build();
    }

    public ReviewResponse toReviewResponse(Review review) {
        return ReviewResponse.builder()
            .id(review.getId())
            .rating(review.getRating())
            .comment(review.getComment())
            .reviewerName(review.getReviewerName())
            .createdAt(review.getCreatedAt())
            .build();
    }

    private int calculateSavingsPercent(BigDecimal originalPrice, BigDecimal price) {
        if (originalPrice == null || price == null
                || originalPrice.compareTo(BigDecimal.ZERO) == 0) {
            return 0;
        }
        return (int) Math.round(
            originalPrice.subtract(price)
                .divide(originalPrice, 6, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(100))
                .doubleValue()
        );
    }
}
