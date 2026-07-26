package com.bookswap.dto.listing;

import com.bookswap.enums.BookCondition;
import com.bookswap.enums.BookType;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class CreateListingRequest {

    @NotBlank(message = "Title is required")
    private String title;

    @NotBlank(message = "Author is required")
    private String author;

    @NotBlank(message = "Subject is required")
    private String subject;

    @NotNull(message = "Book type is required")
    private BookType type;

    @NotNull(message = "Condition is required")
    private BookCondition condition;

    @NotBlank(message = "Description is required")
    @Size(min = 10, message = "Description must be at least 10 characters")
    private String description;

    @NotNull(message = "Price is required")
    @Positive(message = "Price must be positive")
    private BigDecimal price;

    @NotNull(message = "Original price is required")
    @Positive(message = "Original price must be positive")
    private BigDecimal originalPrice;

    private String edition;

    private String isbn;

    private String imageUrl;

    @NotBlank(message = "Pickup location is required")
    @Size(min = 5, message = "Pickup location must be at least 5 characters")
    private String pickupLocation;
}

