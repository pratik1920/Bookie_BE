package com.bookswap.dto.order;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MyOrderResponse {
    private String orderId;
    private String buyerId;
    private String sellerId;
    private String sellerName;
    private String sellerUniversity;
    private String paymentMethod;
    private BigDecimal amount;
    private String currency;
    private BigDecimal totalAmount;
    private BigDecimal totalSavings;
    private String pickupLocation;
    private String dropLocation;
    private LocalDateTime orderedAt;
    private String status;
    private List<MyOrderItemResponse> items;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MyOrderItemResponse {
        private String listingId;
        private String title;
        private String author;
        private String subject;
        private String imageUrl;
        private BigDecimal priceAtPurchase;
        private BigDecimal originalPriceAtPurchase;
    }
}
