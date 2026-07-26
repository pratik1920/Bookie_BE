package com.bookswap.controller;

import com.bookswap.dto.listing.BookListingResponse;
import com.bookswap.dto.listing.CreateListingRequest;
import com.bookswap.dto.listing.UpdateListingRequest;
import com.bookswap.enums.BookCondition;
import com.bookswap.enums.BookType;
import com.bookswap.enums.ListingStatus;
import com.bookswap.service.BookListingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/listings")
@RequiredArgsConstructor
@Tag(name = "Book Listings", description = "Manage book listings")
public class BookListingController {

    private final BookListingService bookListingService;

    @GetMapping
    @Operation(summary = "Get paginated listings with optional filters and sorting")
    public ResponseEntity<Page<BookListingResponse>> getListings(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String subject,
            @RequestParam(required = false) BookCondition condition,
            @RequestParam(required = false) BookType type,
            @RequestParam(required = false) ListingStatus status,
            @RequestParam(required = false, defaultValue = "NEWEST_FIRST") String sortBy,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {

        return ResponseEntity.ok(
            bookListingService.getListings(search, subject, condition, type, status, sortBy, page, size));
    }

    @GetMapping("/my")
    @Operation(summary = "Get current user's listings grouped by status",
               security = @SecurityRequirement(name = "Bearer Authentication"))
    public ResponseEntity<Map<ListingStatus, List<BookListingResponse>>> getMyListings(
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(bookListingService.getMyListings(userDetails.getUsername()));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a single listing by ID (increments view count)")
    public ResponseEntity<BookListingResponse> getListingById(@PathVariable UUID id) {
        return ResponseEntity.ok(bookListingService.getListingById(id));
    }

    @PostMapping
    @Operation(summary = "Create a new listing",
               security = @SecurityRequirement(name = "Bearer Authentication"))
    public ResponseEntity<BookListingResponse> createListing(
            @Valid @RequestBody CreateListingRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(bookListingService.createListing(request, userDetails.getUsername()));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a listing (owner only)",
               security = @SecurityRequirement(name = "Bearer Authentication"))
    public ResponseEntity<BookListingResponse> updateListing(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateListingRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(bookListingService.updateListing(id, request, userDetails.getUsername()));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Change listing status (owner only)",
               security = @SecurityRequirement(name = "Bearer Authentication"))
    public ResponseEntity<BookListingResponse> updateStatus(
            @PathVariable UUID id,
            @RequestParam ListingStatus status,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(bookListingService.updateStatus(id, status, userDetails.getUsername()));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a listing (owner only)",
               security = @SecurityRequirement(name = "Bearer Authentication"))
    public ResponseEntity<Void> deleteListing(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails userDetails) {
        bookListingService.deleteListing(id, userDetails.getUsername());
        return ResponseEntity.noContent().build();
    }
}

