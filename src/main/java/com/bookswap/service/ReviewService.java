package com.bookswap.service;

import com.bookswap.dto.review.CreateReviewRequest;
import com.bookswap.dto.review.ReviewResponse;
import com.bookswap.entity.Review;
import com.bookswap.entity.User;
import com.bookswap.exception.ResourceNotFoundException;
import com.bookswap.mapper.BookListingMapper;
import com.bookswap.repository.ReviewRepository;
import com.bookswap.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final UserRepository userRepository;
    private final BookListingMapper mapper;

    @Transactional
    public ReviewResponse createReview(UUID sellerId, CreateReviewRequest request, String reviewerEmail) {
        User seller = userRepository.findById(sellerId)
            .orElseThrow(() -> new ResourceNotFoundException("Seller not found with id: " + sellerId));

        User reviewer = userRepository.findByEmail(reviewerEmail)
            .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + reviewerEmail));

        Review review = Review.builder()
            .rating(request.getRating())
            .comment(request.getComment())
            .reviewerName(reviewer.getName())
            .seller(seller)
            .build();

        review = reviewRepository.save(review);

        // Recalculate seller's average rating
        Double avgRating = reviewRepository.findAverageRatingBySeller(seller);
        if (avgRating != null) {
            seller.setRating(Math.round(avgRating * 10.0) / 10.0);
            userRepository.save(seller);
        }

        return mapper.toReviewResponse(review);
    }

    @Transactional(readOnly = true)
    public Page<ReviewResponse> getReviewsForSeller(UUID sellerId, Pageable pageable) {
        User seller = userRepository.findById(sellerId)
            .orElseThrow(() -> new ResourceNotFoundException("Seller not found with id: " + sellerId));
        return reviewRepository.findBySellerOrderByCreatedAtDesc(seller, pageable)
            .map(mapper::toReviewResponse);
    }
}

