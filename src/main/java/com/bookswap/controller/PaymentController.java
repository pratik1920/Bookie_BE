package com.bookswap.controller;

import com.bookswap.dto.CreateOrderRequest;
import com.bookswap.dto.PaymentResponse;
import com.bookswap.dto.PaymentVerifyRequest;
import com.bookswap.dto.checkout.CheckoutRequest;
import com.bookswap.dto.payment.PaymentSessionResponse;
import com.bookswap.dto.payment.PaymentVerificationResponse;
import com.bookswap.service.PaymentService;
import com.razorpay.RazorpayException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/payment")
@RequiredArgsConstructor
@Tag(name = "Payments", description = "Payment session, verification and webhook APIs")
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping("/create-order")
    @Operation(summary = "Legacy Razorpay order creation endpoint")
    public ResponseEntity<PaymentResponse> createOrder(
        @RequestBody CreateOrderRequest request
    ) throws RazorpayException {
        return ResponseEntity.ok(paymentService.createOrder(request));
    }

    @PostMapping("/initiate")
    @Operation(summary = "Initiate checkout payment session",
        security = @SecurityRequirement(name = "Bearer Authentication"))
    public ResponseEntity<PaymentSessionResponse> initiate(
        @AuthenticationPrincipal UserDetails userDetails,
        @Valid @RequestBody CheckoutRequest request
    ) {
        return ResponseEntity.ok(paymentService.initiatePaymentSession(request, userDetails.getUsername()));
    }

    @PostMapping("/verify")
    @Operation(summary = "Verify Razorpay payment and finalize order",
        security = @SecurityRequirement(name = "Bearer Authentication"))
    public ResponseEntity<PaymentVerificationResponse> verify(
        @AuthenticationPrincipal UserDetails userDetails,
        @Valid @RequestBody PaymentVerifyRequest request
    ) {
        return ResponseEntity.ok(paymentService.verifyPayment(request, userDetails.getUsername()));
    }

    @PostMapping("/webhook")
    @Operation(summary = "Razorpay webhook receiver")
    public ResponseEntity<Map<String, String>> webhook(
        @RequestHeader(name = "X-Razorpay-Signature", required = false) String signature,
        @RequestBody String payload
    ) {
        paymentService.handleWebhook(payload, signature);
        return ResponseEntity.ok(Map.of("status", "ok"));
    }
}
