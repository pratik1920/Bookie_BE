package com.bookswap.dto.listing;

import com.bookswap.dto.seller.SellerResponse;
import com.bookswap.enums.BookCondition;
import com.bookswap.enums.BookType;
import com.bookswap.enums.ListingStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BookListingResponse {
    private UUID id;
    private String title;
    private String email;
    private String author;
    private String subject;
    private BookType type;
    private BookCondition condition;
    private String description;
    private BigDecimal price;
    private BigDecimal originalPrice;
    private int savingsPercent;
    private String edition;
    private String isbn;
    private String imageUrl;
    private String pickupLocation;
    private LocalDate postedDate;
    private ListingStatus status;
    private int viewCount;
    private SellerResponse seller;

}

