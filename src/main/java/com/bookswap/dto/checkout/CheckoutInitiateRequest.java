package com.bookswap.dto.checkout;

import com.bookswap.enums.PaymentMethod;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CheckoutInitiateRequest {
    private String sellerId;
    private List<CheckoutRequest.CheckoutItemRequest> items;
    private CheckoutRequest.DeliveryRequest delivery;
    private CheckoutRequest.PaymentRequest payment;

    private List<String> listingIds;
    private String pickupLocation;
    private String dropLocation;
    private String paymentMethod;
    private String upiId;
    private String cardNumberLast4;
    private String cardHolder;

    public PaymentMethod resolvedPaymentMethod() {
        if (payment != null && payment.getMethod() != null) {
            return payment.getMethod();
        }
        if (paymentMethod == null || paymentMethod.isBlank()) {
            return null;
        }
        return PaymentMethod.valueOf(paymentMethod.trim().toUpperCase());
    }
}
