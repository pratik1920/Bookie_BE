package com.bookswap.controller;

import com.bookswap.dto.PaymentVerifyRequest;
import com.bookswap.dto.checkout.CheckoutInitiateRequest;
import com.bookswap.dto.checkout.CheckoutInitiateResponse;
import com.bookswap.dto.checkout.CheckoutRequest;
import com.bookswap.dto.checkout.CheckoutResponse;
import com.bookswap.dto.checkout.CheckoutVerifyRequest;
import com.bookswap.dto.checkout.CheckoutVerifyResponse;
import com.bookswap.dto.payment.PaymentSessionResponse;
import com.bookswap.dto.payment.PaymentVerificationResponse;
import com.bookswap.enums.PaymentMethod;
import com.bookswap.exception.ContractApiException;
import com.bookswap.service.CheckoutService;
import com.bookswap.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/orders/checkout")
@RequiredArgsConstructor
@Tag(name = "Checkout", description = "Checkout and payment APIs")
public class CheckoutController {

    private final CheckoutService checkoutService;
    private final PaymentService paymentService;

    @PostMapping
    @Operation(summary = "Create order from cart and process payment",
        security = @SecurityRequirement(name = "Bearer Authentication"))
    public ResponseEntity<CheckoutResponse> checkout(
        @AuthenticationPrincipal UserDetails userDetails,
        @Valid @RequestBody CheckoutRequest request
    ) {
        return ResponseEntity.ok(checkoutService.checkout(request, userDetails.getUsername()));
    }

    @PostMapping("/initiate")
    @Operation(summary = "Initiate payment flow",
        security = @SecurityRequirement(name = "Bearer Authentication"))
    public ResponseEntity<CheckoutInitiateResponse> initiate(
        @AuthenticationPrincipal UserDetails userDetails,
        @RequestBody CheckoutInitiateRequest request
    ) {
        CheckoutRequest normalized = normalizeRequest(request);
        if (normalized.getPayment().getMethod() == PaymentMethod.CASH) {
            CheckoutResponse cashResponse = checkoutService.checkout(normalized, userDetails.getUsername());
            return ResponseEntity.ok(CheckoutInitiateResponse.builder()
                .checkoutId(cashResponse.getOrderId())
                .gateway("NONE")
                .orderId(cashResponse.getOrderId())
                .status(cashResponse.getStatus())
                .message(cashResponse.getMessage())
                .build());
        }

        PaymentSessionResponse session = paymentService.initiatePaymentSession(normalized, userDetails.getUsername());
        return ResponseEntity.ok(CheckoutInitiateResponse.builder()
            .checkoutId(session.getInternalOrderId())
            .gateway("RAZORPAY")
            .orderId(session.getInternalOrderId())
            .status("PENDING")
            .message("Payment initiated")
            .razorpayKeyId(session.getRazorpayKey())
            .razorpayOrderId(session.getRazorpayOrderId())
            .amountInPaise(session.getAmount())
            .currency(session.getCurrency())
            .name("BookSwap")
            .description("Book marketplace checkout")
            .build());
    }

    @PostMapping("/verify")
    @Operation(summary = "Verify payment and finalize order",
        security = @SecurityRequirement(name = "Bearer Authentication"))
    public ResponseEntity<CheckoutVerifyResponse> verify(
        @AuthenticationPrincipal UserDetails userDetails,
        @Valid @RequestBody CheckoutVerifyRequest request
    ) {
        PaymentVerifyRequest verifyRequest = new PaymentVerifyRequest();
        verifyRequest.setInternalOrderId(request.getCheckoutId());
        verifyRequest.setRazorpayOrderId(request.getRazorpayOrderId());
        verifyRequest.setRazorpayPaymentId(request.getRazorpayPaymentId());
        verifyRequest.setRazorpaySignature(request.getRazorpaySignature());

        PaymentVerificationResponse result = paymentService.verifyPayment(verifyRequest, userDetails.getUsername());
        String status = "FAILED";
        if (!"PAYMENT_FAILED".equalsIgnoreCase(result.getStatus())
            && !"FAILED".equalsIgnoreCase(result.getStatus())) {
            status = "PLACED";
        }
        return ResponseEntity.ok(CheckoutVerifyResponse.builder()
            .orderId(result.getInternalOrderId())
            .status(status)
            .message("PLACED".equals(status) ? "Payment verified successfully" : "Payment verification failed")
            .build());
    }

    private CheckoutRequest normalizeRequest(CheckoutInitiateRequest request) {
        if (request == null) {
            throw new ContractApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                "Request body is required", null);
        }

        PaymentMethod method;
        try {
            method = request.resolvedPaymentMethod();
        } catch (IllegalArgumentException ex) {
            throw new ContractApiException(HttpStatus.BAD_REQUEST, "PAYMENT_VALIDATION_FAILED",
                "Invalid payment method", null);
        }
        if (method == null) {
            throw new ContractApiException(HttpStatus.BAD_REQUEST, "PAYMENT_VALIDATION_FAILED",
                "payment.method or paymentMethod is required", null);
        }

        String sellerId = request.getSellerId();

        List<CheckoutRequest.CheckoutItemRequest> items = request.getItems();
        if (items == null || items.isEmpty()) {
            if (request.getListingIds() != null && !request.getListingIds().isEmpty()) {
                items = request.getListingIds().stream()
                    .map(id -> CheckoutRequest.CheckoutItemRequest.builder().listingId(id).build())
                    .toList();
            }
        }

        String pickupLocation = request.getDelivery() != null ? request.getDelivery().getPickupLocation() : null;
        if (pickupLocation == null || pickupLocation.isBlank()) {
            pickupLocation = request.getPickupLocation();
        }
        String dropLocation = request.getDelivery() != null ? request.getDelivery().getDropLocation() : null;
        if (dropLocation == null || dropLocation.isBlank()) {
            dropLocation = request.getDropLocation();
        }
        if (pickupLocation == null || pickupLocation.isBlank() || dropLocation == null || dropLocation.isBlank()) {
            throw new ContractApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                "pickup/drop locations are required", null);
        }

        CheckoutRequest.PaymentRequest payment = request.getPayment() != null
            ? request.getPayment()
            : CheckoutRequest.PaymentRequest.builder().build();
        payment.setMethod(method);
        if ((payment.getUpiId() == null || payment.getUpiId().isBlank()) && request.getUpiId() != null) {
            payment.setUpiId(request.getUpiId());
        }
        if ((payment.getCardNumberLast4() == null || payment.getCardNumberLast4().isBlank())
            && request.getCardNumberLast4() != null) {
            payment.setCardNumberLast4(request.getCardNumberLast4());
        }
        if ((payment.getCardHolder() == null || payment.getCardHolder().isBlank()) && request.getCardHolder() != null) {
            payment.setCardHolder(request.getCardHolder());
        }

        return CheckoutRequest.builder()
            .sellerId(sellerId)
            .items(items)
            .payment(payment)
            .delivery(CheckoutRequest.DeliveryRequest.builder()
                .pickupLocation(pickupLocation)
                .dropLocation(dropLocation)
                .build())
            .build();
    }
}
