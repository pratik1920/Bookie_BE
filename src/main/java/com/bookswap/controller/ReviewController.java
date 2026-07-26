package com.bookswap.controller;

import com.bookswap.dto.review.CreateReviewRequest;
import com.bookswap.dto.review.ReviewResponse;
import com.bookswap.service.ReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/reviews")
@RequiredArgsConstructor
@Tag(name = "Reviews", description = "Post and retrieve seller reviews")
public class ReviewController {

    private final ReviewService reviewService;

    @PostMapping("/sellers/{sellerId}")
    @Operation(summary = "Post a review for a seller",
               security = @SecurityRequirement(name = "Bearer Authentication"))
    public ResponseEntity<ReviewResponse> createReview(
            @PathVariable UUID sellerId,
            @Valid @RequestBody CreateReviewRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(reviewService.createReview(sellerId, request, userDetails.getUsername()));
    }

    @GetMapping("/sellers/{sellerId}")
    @Operation(summary = "Get all reviews for a seller (paginated)")
    public ResponseEntity<Page<ReviewResponse>> getReviews(
            @PathVariable UUID sellerId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(reviewService.getReviewsForSeller(sellerId, PageRequest.of(page, size)));
    }
}

