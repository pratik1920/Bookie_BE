package com.bookswap.service;

import com.bookswap.dto.listing.BookListingResponse;
import com.bookswap.dto.listing.CreateListingRequest;
import com.bookswap.dto.listing.UpdateListingRequest;
import com.bookswap.entity.BookListing;
import com.bookswap.entity.User;
import com.bookswap.enums.BookCondition;
import com.bookswap.enums.BookType;
import com.bookswap.enums.ListingStatus;
import com.bookswap.exception.ResourceNotFoundException;
import com.bookswap.exception.UnauthorizedException;
import com.bookswap.mapper.BookListingMapper;
import com.bookswap.repository.BookListingRepository;
import com.bookswap.repository.UserRepository;
import com.bookswap.specification.BookListingSpecification;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class BookListingService {

    private final BookListingRepository bookListingRepository;
    private final UserRepository userRepository;
    private final BookListingMapper mapper;

    @Transactional(readOnly = true)
    public Page<BookListingResponse> getListings(
            String search, String subject, BookCondition condition,
            BookType type, ListingStatus status, String sortBy,
            int page, int size) {

        Specification<BookListing> spec =
            BookListingSpecification.withFilters(search, subject, condition, type, status);

        if ("BEST_SAVINGS".equalsIgnoreCase(sortBy)) {
            return bookListingRepository.findAllSortedBySavings(spec, page, size)
                .map(mapper::toBookListingResponse);
        }

        Sort sort = switch (sortBy != null ? sortBy.toUpperCase() : "NEWEST_FIRST") {
            case "PRICE_LOW_TO_HIGH" -> Sort.by(Sort.Direction.ASC, "price");
            case "PRICE_HIGH_TO_LOW" -> Sort.by(Sort.Direction.DESC, "price");
            default -> Sort.by(Sort.Direction.DESC, "postedDate");
        };

        Pageable pageable = PageRequest.of(page, size, sort);
        return bookListingRepository.findAll(spec, pageable).map(mapper::toBookListingResponse);
    }

    @Transactional
    public BookListingResponse getListingById(UUID id) {
        BookListing listing = bookListingRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Listing not found with id: " + id));
        listing.setViewCount(listing.getViewCount() + 1);
        bookListingRepository.save(listing);
        return mapper.toBookListingResponse(listing);
    }

    @Transactional
    public BookListingResponse createListing(CreateListingRequest request, String email) {
        User seller = userRepository.findByEmail(email)
            .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + email));

        BookListing listing = BookListing.builder()
            .title(request.getTitle())
            .author(request.getAuthor())
            .subject(request.getSubject())
            .type(request.getType())
            .condition(request.getCondition())
            .description(request.getDescription())
            .price(request.getPrice())
            .originalPrice(request.getOriginalPrice())
            .edition(request.getEdition())
            .isbn(request.getIsbn())
            .imageUrl(request.getImageUrl())
            .pickupLocation(request.getPickupLocation())
            .postedDate(LocalDate.now())
            .status(ListingStatus.ACTIVE)
            .viewCount(0)
            .seller(seller)
            .build();

        return mapper.toBookListingResponse(bookListingRepository.save(listing));
    }

    @Transactional
    public BookListingResponse updateListing(UUID id, UpdateListingRequest request, String email) {
        BookListing listing = bookListingRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Listing not found with id: " + id));

        assertOwner(listing, email);

        listing.setTitle(request.getTitle());
        listing.setAuthor(request.getAuthor());
        listing.setSubject(request.getSubject());
        listing.setType(request.getType());
        listing.setCondition(request.getCondition());
        listing.setDescription(request.getDescription());
        listing.setPrice(request.getPrice());
        listing.setOriginalPrice(request.getOriginalPrice());
        listing.setEdition(request.getEdition());
        listing.setIsbn(request.getIsbn());
        listing.setImageUrl(request.getImageUrl());
        listing.setPickupLocation(request.getPickupLocation());

        return mapper.toBookListingResponse(bookListingRepository.save(listing));
    }

    @Transactional
    public BookListingResponse updateStatus(UUID id, ListingStatus newStatus, String email) {
        BookListing listing = bookListingRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Listing not found with id: " + id));

        assertOwner(listing, email);

        ListingStatus oldStatus = listing.getStatus();
        listing.setStatus(newStatus);
        bookListingRepository.save(listing);

        // Atomically increment totalSales when transitioning to SOLD
        if (newStatus == ListingStatus.SOLD && oldStatus != ListingStatus.SOLD) {
            User seller = listing.getSeller();
            seller.setTotalSales(seller.getTotalSales() + 1);
            userRepository.save(seller);
        }

        return mapper.toBookListingResponse(listing);
    }

    @Transactional
    public void deleteListing(UUID id, String email) {
        BookListing listing = bookListingRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Listing not found with id: " + id));

        assertOwner(listing, email);
        bookListingRepository.delete(listing);
    }

    @Transactional(readOnly = true)
    public Map<ListingStatus, List<BookListingResponse>> getMyListings(String email) {
        User user = userRepository.findByEmail(email)
            .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + email));

        List<BookListing> listings = bookListingRepository.findBySellerOrderByCreatedAtDesc(user);

        Map<ListingStatus, List<BookListingResponse>> grouped =
            new EnumMap<>(ListingStatus.class);

        for (ListingStatus s : ListingStatus.values()) {
            grouped.put(s, List.of());
        }

        Map<ListingStatus, List<BookListingResponse>> computed = listings.stream()
            .collect(Collectors.groupingBy(
                BookListing::getStatus,
                () -> new EnumMap<>(ListingStatus.class),
                Collectors.mapping(mapper::toBookListingResponse, Collectors.toList())
            ));

        grouped.putAll(computed);
        return grouped;
    }

    private void assertOwner(BookListing listing, String email) {
        if (!listing.getSeller().getEmail().equals(email)) {
            throw new UnauthorizedException("You are not authorized to modify this listing");
        }
    }
}

