package com.bookswap.dto.checkout;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CheckoutResponse {
    private String orderId;
    private String status;
    private String message;
    private LocalDateTime orderedAt;
    private String pickupLocation;
    private String dropLocation;
    private List<CheckoutLineItemSummary> items;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CheckoutLineItemSummary {
        private String listingId;
        private String title;
        private BigDecimal priceAtPurchase;
        private BigDecimal originalPriceAtPurchase;
    }
}
