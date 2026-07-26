package com.bookswap.dto.payment;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentVerificationResponse {
    private String internalOrderId;
    private String status;
    private String razorpayOrderId;
    private String razorpayPaymentId;
    private String transferStatus;
}
