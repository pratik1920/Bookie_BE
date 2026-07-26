package com.bookswap.dto.cart;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CartItemResponse {
    private String listingId;
    private String title;
    private String author;
    private String subject;
    private BigDecimal price;
    private BigDecimal originalPrice;
    private String imageUrl;
    private String pickupLocation;
}

