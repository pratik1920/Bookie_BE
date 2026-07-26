package com.bookswap.service;

import com.bookswap.dto.listing.BookListingResponse;
import com.bookswap.dto.review.ReviewResponse;
import com.bookswap.dto.seller.SellerResponse;
import com.bookswap.dto.seller.UpdateSellerUpiRequest;
import com.bookswap.entity.User;
import com.bookswap.enums.ListingStatus;
import com.bookswap.exception.ApiException;
import com.bookswap.exception.ResourceNotFoundException;
import com.bookswap.mapper.BookListingMapper;
import com.bookswap.repository.BookListingRepository;
import com.bookswap.repository.ReviewRepository;
import com.bookswap.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SellerService {

    private final UserRepository userRepository;
    private final BookListingRepository bookListingRepository;
    private final ReviewRepository reviewRepository;
    private final BookListingMapper mapper;

    @Transactional(readOnly = true)
    public SellerResponse getSellerProfile(UUID sellerId) {
        User seller = userRepository.findById(sellerId)
            .orElseThrow(() -> new ResourceNotFoundException("Seller not found with id: " + sellerId));
        return mapper.toSellerResponse(seller);
    }

    @Transactional(readOnly = true)
    public Page<BookListingResponse> getSellerListings(UUID sellerId, Pageable pageable) {
        userRepository.findById(sellerId)
            .orElseThrow(() -> new ResourceNotFoundException("Seller not found with id: " + sellerId));
        return bookListingRepository.findBySellerIdAndStatus(sellerId, ListingStatus.ACTIVE, pageable)
            .map(mapper::toBookListingResponse);
    }

    @Transactional(readOnly = true)
    public Page<ReviewResponse> getSellerReviews(UUID sellerId, Pageable pageable) {
        User seller = userRepository.findById(sellerId)
            .orElseThrow(() -> new ResourceNotFoundException("Seller not found with id: " + sellerId));
        return reviewRepository.findBySellerOrderByCreatedAtDesc(seller, pageable)
            .map(mapper::toReviewResponse);
    }

    @Transactional
    public SellerResponse updateSellerUpi(UUID sellerId, String currentUserEmail, UpdateSellerUpiRequest request) {
        User currentUser = userRepository.findByEmailIgnoreCase(currentUserEmail)
            .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + currentUserEmail));
        if (!currentUser.getId().equals(sellerId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "SELLER_UPDATE_FORBIDDEN",
                "You can update only your own seller profile");
        }

        if (request.getUpiId() != null) {
            currentUser.setUpiId(request.getUpiId().trim());
        }
        if (request.getUpiQrImageUrl() != null) {
            currentUser.setUpiQrImageUrl(request.getUpiQrImageUrl().trim());
        }

        User updatedSeller = userRepository.save(currentUser);
        return mapper.toSellerResponse(updatedSeller);
    }
}
