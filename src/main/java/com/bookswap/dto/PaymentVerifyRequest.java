package com.bookswap.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class PaymentVerifyRequest {

    @NotBlank(message = "internalOrderId is required")
    private String internalOrderId;

    @JsonProperty("razorpay_order_id")
    @JsonAlias("razorpayOrderId")
    @NotBlank(message = "razorpay_order_id is required")
    private String razorpayOrderId;

    @JsonProperty("razorpay_payment_id")
    @JsonAlias("razorpayPaymentId")
    @NotBlank(message = "razorpay_payment_id is required")
    private String razorpayPaymentId;

    @JsonProperty("razorpay_signature")
    @JsonAlias("razorpaySignature")
    @NotBlank(message = "razorpay_signature is required")
    private String razorpaySignature;
}