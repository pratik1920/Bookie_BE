package com.bookswap.dto.checkout;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CheckoutVerifyRequest {
    @NotBlank(message = "checkoutId is required")
    @JsonAlias("internalOrderId")
    private String checkoutId;

    @NotBlank(message = "razorpayOrderId is required")
    @JsonAlias("razorpay_order_id")
    private String razorpayOrderId;

    @NotBlank(message = "razorpayPaymentId is required")
    @JsonAlias("razorpay_payment_id")
    private String razorpayPaymentId;

    @NotBlank(message = "razorpaySignature is required")
    @JsonAlias("razorpay_signature")
    private String razorpaySignature;
}
