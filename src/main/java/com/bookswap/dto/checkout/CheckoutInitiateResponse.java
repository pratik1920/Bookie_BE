package com.bookswap.dto.checkout;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CheckoutInitiateResponse {
    private String checkoutId;
    private String gateway;
    private String razorpayKeyId;
    private String razorpayOrderId;
    private Integer amountInPaise;
    private String currency;
    private String name;
    private String description;
    private String orderId;
    private String status;
    private String message;
}
