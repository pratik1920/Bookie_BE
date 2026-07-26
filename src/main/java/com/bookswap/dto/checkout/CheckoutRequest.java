package com.bookswap.dto.checkout;

import com.bookswap.enums.PaymentMethod;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CheckoutRequest {

    @NotBlank(message = "sellerId is required")
    private String sellerId;

    @NotEmpty(message = "items are required")
    @Valid
    private List<CheckoutItemRequest> items;

    @NotNull(message = "payment is required")
    @Valid
    private PaymentRequest payment;

    @NotNull(message = "delivery is required")
    @Valid
    private DeliveryRequest delivery;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CheckoutItemRequest {
        @NotBlank(message = "listingId is required")
        private String listingId;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PaymentRequest {
        @NotNull(message = "method is required")
        private PaymentMethod method;
        private String cardHolder;
        private String cardNumberLast4;
        private String upiId;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DeliveryRequest {
        @NotBlank(message = "pickupLocation is required")
        @Size(min = 5, message = "pickupLocation must be at least 5 characters")
        private String pickupLocation;

        @NotBlank(message = "dropLocation is required")
        @Size(min = 5, message = "dropLocation must be at least 5 characters")
        private String dropLocation;
    }
}

