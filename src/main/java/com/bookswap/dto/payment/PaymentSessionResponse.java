package com.bookswap.dto.payment;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentSessionResponse {
    private String razorpayKey;
    private String razorpayOrderId;
    private Integer amount;
    private String currency;
    private String internalOrderId;
}
