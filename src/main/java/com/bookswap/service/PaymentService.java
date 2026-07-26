package com.bookswap.service;

import com.bookswap.dto.CreateOrderRequest;
import com.bookswap.dto.PaymentResponse;
import com.bookswap.dto.PaymentVerifyRequest;
import com.bookswap.dto.checkout.CheckoutRequest;
import com.bookswap.dto.payment.PaymentSessionResponse;
import com.bookswap.dto.payment.PaymentVerificationResponse;
import com.bookswap.entity.BookListing;
import com.bookswap.entity.Cart;
import com.bookswap.entity.CartItem;
import com.bookswap.entity.OrderEntity;
import com.bookswap.entity.OrderItem;
import com.bookswap.entity.Payment;
import com.bookswap.entity.PayoutTransfer;
import com.bookswap.entity.User;
import com.bookswap.enums.ListingStatus;
import com.bookswap.enums.OrderStatus;
import com.bookswap.enums.PaymentMethod;
import com.bookswap.enums.PaymentStatus;
import com.bookswap.enums.TransferStatus;
import com.bookswap.exception.ApiException;
import com.bookswap.exception.ResourceNotFoundException;
import com.bookswap.repository.BookListingRepository;
import com.bookswap.repository.CartRepository;
import com.bookswap.repository.OrderRepository;
import com.bookswap.repository.PaymentRepository;
import com.bookswap.repository.PayoutTransferRepository;
import com.bookswap.repository.UserRepository;
import com.razorpay.Order;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import com.razorpay.Transfer;
import com.razorpay.Utils;
import lombok.RequiredArgsConstructor;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PaymentService {

    private final RazorpayClient razorpayClient;
    private final UserRepository userRepository;
    private final CartRepository cartRepository;
    private final BookListingRepository bookListingRepository;
    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final PayoutTransferRepository payoutTransferRepository;

    @Value("${razorpay.key-id}")
    private String keyId;

    @Value("${razorpay.key-secret}")
    private String keySecret;

    @Value("${razorpay.webhook-secret:}")
    private String webhookSecret;

    public PaymentResponse createOrder(CreateOrderRequest request) throws RazorpayException {
        ensureRazorpayCredentialsConfigured();
        JSONObject obj = new JSONObject();
        obj.put("amount", toPaise(BigDecimal.valueOf(request.getAmount())));
        obj.put("currency", request.getCurrency());
        obj.put("receipt", UUID.randomUUID().toString());

        Order order = razorpayClient.orders.create(obj);
        return new PaymentResponse(order.get("id"), order.get("amount"), order.get("currency"), keyId);
    }

    @Transactional
    public PaymentSessionResponse initiatePaymentSession(CheckoutRequest request, String buyerEmail) {
        ensureRazorpayCredentialsConfigured();
        CheckoutContext context = validateCheckoutRequest(request, buyerEmail);
        if (context.paymentMethod() == PaymentMethod.CASH) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PAYMENT_METHOD_NOT_SUPPORTED",
                "CASH is not supported in Razorpay payment session");
        }

        OrderEntity order = OrderEntity.builder()
            .buyer(context.buyer())
            .seller(context.cart().getSeller())
            .sellerNameSnapshot(context.cart().getSeller().getName())
            .sellerUniversitySnapshot(context.cart().getSeller().getUniversity())
            .paymentMethod(context.paymentMethod())
            .status(OrderStatus.PENDING_PAYMENT)
            .subtotal(context.subtotal())
            .currency("INR")
            .totalSavings(context.totalSavings())
            .pickupLocation(request.getDelivery().getPickupLocation())
            .dropLocation(request.getDelivery().getDropLocation())
            .build();

        List<OrderItem> orderItems = context.listings().stream()
            .map(listing -> {
                CartItem cartItem = context.cartItemByListing().get(listing.getId());
                return OrderItem.builder()
                    .order(order)
                    .listing(listing)
                    .listingIdSnapshot(listing.getId())
                    .titleSnapshot(listing.getTitle())
                    .authorSnapshot(listing.getAuthor())
                    .subjectSnapshot(listing.getSubject())
                    .imageUrlSnapshot(listing.getImageUrl())
                    .finalPrice(cartItem.getUnitPriceSnapshot())
                    .originalPrice(cartItem.getOriginalPriceSnapshot())
                    .build();
            })
            .toList();
        order.setItems(new ArrayList<>(orderItems));
        OrderEntity savedOrder = orderRepository.save(order);

        int amountInPaise = toPaise(savedOrder.getSubtotal());
        JSONObject razorpayOrderRequest = new JSONObject();
        razorpayOrderRequest.put("amount", amountInPaise);
        razorpayOrderRequest.put("currency", savedOrder.getCurrency());
        razorpayOrderRequest.put("receipt", savedOrder.getId().toString());
        razorpayOrderRequest.put("notes", new JSONObject().put("internalOrderId", savedOrder.getId().toString()));

        try {
            Order razorpayOrder = razorpayClient.orders.create(razorpayOrderRequest);
            savedOrder.setRazorpayOrderId(razorpayOrder.get("id"));
            orderRepository.save(savedOrder);
        } catch (RazorpayException ex) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "PAYMENT_PROVIDER_ERROR",
                "Unable to initiate payment session",
                providerErrorDetails(ex));
        }

        upsertPayment(savedOrder, PaymentStatus.PENDING, savedOrder.getRazorpayOrderId());

        return PaymentSessionResponse.builder()
            .razorpayKey(keyId)
            .razorpayOrderId(savedOrder.getRazorpayOrderId())
            .amount(amountInPaise)
            .currency(savedOrder.getCurrency())
            .internalOrderId(savedOrder.getId().toString())
            .build();
    }

    @Transactional
    public PaymentVerificationResponse verifyPayment(PaymentVerifyRequest request, String buyerEmail) {
        ensureRazorpayCredentialsConfigured();
        validateVerifyPayload(request);
        UUID internalOrderId = parseUuid(request.getInternalOrderId(), "internalOrderId");

        User buyer = userRepository.findByEmailIgnoreCase(buyerEmail)
            .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + buyerEmail));

        OrderEntity order = orderRepository.findById(internalOrderId)
            .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + internalOrderId));
        if (!order.getBuyer().getId().equals(buyer.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ORDER_ACCESS_DENIED",
                "Buyer is not authorized to verify this order");
        }
        if (order.getRazorpayOrderId() == null || !order.getRazorpayOrderId().equals(request.getRazorpayOrderId())) {
            throw new ApiException(HttpStatus.CONFLICT, "PAYMENT_ORDER_MISMATCH",
                "Razorpay order id does not match internal order");
        }

        if (!isPaymentSignatureValid(request)) {
            markPaymentFailed(order, request.getRazorpayPaymentId(), "signature_verification_failed");
            throw new ApiException(HttpStatus.BAD_REQUEST, "PAYMENT_SIGNATURE_INVALID", "Payment signature is invalid");
        }

        try {
            com.razorpay.Payment razorpayPayment = razorpayClient.payments.fetch(request.getRazorpayPaymentId());
            String remoteOrderId = razorpayPayment.get("order_id");
            String remoteStatus = razorpayPayment.get("status");

            if (!order.getRazorpayOrderId().equals(remoteOrderId)) {
                markPaymentFailed(order, request.getRazorpayPaymentId(), "remote_order_id_mismatch");
                throw new ApiException(HttpStatus.CONFLICT, "PAYMENT_ORDER_MISMATCH",
                    "Fetched payment does not belong to this order");
            }

            if (!"captured".equalsIgnoreCase(remoteStatus)) {
                if ("authorized".equalsIgnoreCase(remoteStatus)) {
                    order.setStatus(OrderStatus.PAYMENT_AUTHORIZED);
                    orderRepository.save(order);
                } else {
                    markPaymentFailed(order, request.getRazorpayPaymentId(), "payment_not_captured:" + remoteStatus);
                }
                throw new ApiException(HttpStatus.CONFLICT, "PAYMENT_NOT_CAPTURED",
                    "Payment is not captured yet");
            }
        } catch (RazorpayException ex) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "PAYMENT_PROVIDER_ERROR",
                "Unable to verify payment status", providerErrorDetails(ex));
        }

        return finalizeCapturedPayment(order, request.getRazorpayPaymentId());
    }

    @Transactional
    public void handleWebhook(String payload, String signatureHeader) {
        if (!isWebhookSignatureValid(payload, signatureHeader)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "WEBHOOK_SIGNATURE_INVALID", "Invalid webhook signature");
        }

        JSONObject event = new JSONObject(payload);
        String eventType = event.optString("event");

        JSONObject payloadNode = event.optJSONObject("payload");
        JSONObject paymentEntity = payloadNode == null ? null
            : Optional.ofNullable(payloadNode.optJSONObject("payment"))
            .map(obj -> obj.optJSONObject("entity"))
            .orElse(null);
        JSONObject orderEntity = payloadNode == null ? null
            : Optional.ofNullable(payloadNode.optJSONObject("order"))
            .map(obj -> obj.optJSONObject("entity"))
            .orElse(null);

        String razorpayOrderId = paymentEntity != null ? paymentEntity.optString("order_id", null) : null;
        if (isBlank(razorpayOrderId) && orderEntity != null) {
            razorpayOrderId = orderEntity.optString("id", null);
        }
        if (isBlank(razorpayOrderId)) {
            return;
        }

        Optional<OrderEntity> orderOpt = orderRepository.findByRazorpayOrderId(razorpayOrderId);
        if (orderOpt.isEmpty()) {
            return;
        }
        OrderEntity order = orderOpt.get();

        String paymentId = paymentEntity != null ? paymentEntity.optString("id", null) : null;
        switch (eventType) {
            case "payment.authorized" -> {
                if (order.getStatus() == OrderStatus.PENDING_PAYMENT) {
                    order.setStatus(OrderStatus.PAYMENT_AUTHORIZED);
                    orderRepository.save(order);
                }
            }
            case "payment.captured", "order.paid" -> {
                String effectivePaymentId = !isBlank(paymentId)
                    ? paymentId
                    : firstNonBlank(order.getRazorpayPaymentId(), "webhook:" + order.getRazorpayOrderId());
                finalizeCapturedPayment(order, effectivePaymentId);
            }
            case "payment.failed" -> {
                String reason = paymentEntity != null ? paymentEntity.optString("error_description", "payment_failed")
                    : "payment_failed";
                markPaymentFailed(order, paymentId, reason);
            }
            default -> {
            }
        }
    }

    private CheckoutContext validateCheckoutRequest(CheckoutRequest request, String buyerEmail) {
        if (request == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Request body is required");
        }
        if (request.getPayment() == null || request.getPayment().getMethod() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PAYMENT_VALIDATION_FAILED",
                "payment.method is required");
        }
        if (request.getDelivery() == null
            || isBlank(request.getDelivery().getPickupLocation())
            || isBlank(request.getDelivery().getDropLocation())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                "pickup/drop locations are required");
        }

        User buyer = userRepository.findByEmailIgnoreCase(buyerEmail)
            .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + buyerEmail));

        Cart cart = cartRepository.findByBuyer(buyer)
            .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT, "CHECKOUT_EMPTY_CART", "Cart is empty"));
        if (cart.getItems().isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "CHECKOUT_EMPTY_CART", "Cart is empty");
        }

        String effectiveSellerId = !isBlank(request.getSellerId()) ? request.getSellerId() : cart.getSeller().getId().toString();
        UUID requestedSellerId = parseUuid(effectiveSellerId, "sellerId");
        if (!cart.getSeller().getId().equals(requestedSellerId)) {
            throw new ApiException(HttpStatus.CONFLICT, "CART_SELLER_MISMATCH",
                "Cart seller does not match checkout seller");
        }

        List<CheckoutRequest.CheckoutItemRequest> requestedItems = request.getItems();
        if (requestedItems == null || requestedItems.isEmpty()) {
            requestedItems = cart.getItems().stream()
                .map(item -> CheckoutRequest.CheckoutItemRequest.builder()
                    .listingId(item.getListing().getId().toString())
                    .build())
                .toList();
        }

        List<UUID> requestedListingIds = requestedItems.stream()
            .map(item -> parseUuid(item.getListingId(), "listingId"))
            .toList();
        Set<UUID> uniqueRequested = new HashSet<>(requestedListingIds);
        if (uniqueRequested.size() != requestedListingIds.size()) {
            throw new ApiException(HttpStatus.CONFLICT, "CART_DUPLICATE_ITEM",
                "Duplicate listing in checkout request");
        }

        Set<UUID> cartListingIds = cart.getItems().stream()
            .map(cartItem -> cartItem.getListing().getId())
            .collect(Collectors.toSet());
        if (!cartListingIds.equals(uniqueRequested)) {
            throw new ApiException(HttpStatus.CONFLICT, "CHECKOUT_CART_MISMATCH",
                "Checkout items must match current cart items");
        }

        List<BookListing> listings = bookListingRepository.findAllById(requestedListingIds);
        if (listings.size() != requestedListingIds.size()) {
            throw new ApiException(HttpStatus.CONFLICT, "LISTING_NOT_FOUND",
                "One or more listings were not found");
        }

        Map<UUID, CartItem> cartItemByListing = cart.getItems().stream()
            .collect(Collectors.toMap(item -> item.getListing().getId(), Function.identity()));

        for (BookListing listing : listings) {
            if (listing.getStatus() != ListingStatus.ACTIVE) {
                throw new ApiException(HttpStatus.CONFLICT, "LISTING_NOT_ACTIVE",
                    "One or more listings are no longer active");
            }
            if (!listing.getSeller().getId().equals(requestedSellerId)) {
                throw new ApiException(HttpStatus.CONFLICT, "CART_SELLER_MISMATCH",
                    "Listings must belong to one seller");
            }
            if (listing.getSeller().getId().equals(buyer.getId())) {
                throw new ApiException(HttpStatus.FORBIDDEN, "CHECKOUT_SELF_PURCHASE_NOT_ALLOWED",
                    "Buyer cannot checkout their own listing");
            }

            CartItem cartItem = cartItemByListing.get(listing.getId());
            if (cartItem.getUnitPriceSnapshot().compareTo(listing.getPrice()) != 0
                || cartItem.getOriginalPriceSnapshot().compareTo(listing.getOriginalPrice()) != 0) {
                throw new ApiException(HttpStatus.CONFLICT, "CHECKOUT_PRICE_CHANGED",
                    "Price changed for one or more listings");
            }
        }

        BigDecimal subtotal = listings.stream()
            .map(BookListing::getPrice)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalSavings = listings.stream()
            .map(listing -> listing.getOriginalPrice().subtract(listing.getPrice()))
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new CheckoutContext(
            buyer,
            cart,
            listings,
            cartItemByListing,
            subtotal,
            totalSavings,
            request.getPayment().getMethod()
        );
    }

    private PaymentVerificationResponse finalizeCapturedPayment(OrderEntity order, String razorpayPaymentId) {
        if (order.getStatus() == OrderStatus.TRANSFERRED
            && order.getRazorpayPaymentId() != null
            && order.getRazorpayPaymentId().equals(razorpayPaymentId)) {
            return buildVerificationResponse(order, TransferStatus.TRANSFERRED);
        }

        order.setStatus(OrderStatus.PAYMENT_CAPTURED);
        order.setRazorpayPaymentId(razorpayPaymentId);
        if (order.getPaidAt() == null) {
            order.setPaidAt(LocalDateTime.now());
        }
        order.setStatus(OrderStatus.PAID);
        orderRepository.save(order);

        upsertPayment(order, PaymentStatus.SUCCESS, razorpayPaymentId);

        markListingsAsSold(order);

        TransferStatus transferStatus = processSellerTransfer(order);
        return buildVerificationResponse(order, transferStatus);
    }

    private void markListingsAsSold(OrderEntity order) {
        List<BookListing> listings = order.getItems().stream()
            .map(OrderItem::getListing)
            .filter(listing -> listing.getStatus() != ListingStatus.SOLD)
            .toList();
        if (!listings.isEmpty()) {
            listings.forEach(listing -> listing.setStatus(ListingStatus.SOLD));
            bookListingRepository.saveAll(listings);
        }
    }

    private TransferStatus processSellerTransfer(OrderEntity order) {
        Optional<PayoutTransfer> existing = payoutTransferRepository.findByOrder(order);
        if (existing.isPresent() && existing.get().getTransferStatus() == TransferStatus.TRANSFERRED) {
            order.setStatus(OrderStatus.TRANSFERRED);
            orderRepository.save(order);
            return TransferStatus.TRANSFERRED;
        }

        PayoutTransfer payout = existing.orElseGet(() -> PayoutTransfer.builder()
            .order(order)
            .transferAmount(order.getSubtotal())
            .transferStatus(TransferStatus.TRANSFER_PENDING)
            .build());

        String sellerAccountId = order.getSeller().getRazorpayLinkedAccountId();
        payout.setSellerAccountId(sellerAccountId);
        payout.setTransferAmount(order.getSubtotal());

        if (isBlank(sellerAccountId)) {
            payout.setTransferStatus(TransferStatus.TRANSFER_FAILED);
            payout.setFailureReason("Seller linked account not configured");
            payoutTransferRepository.save(payout);
            order.setStatus(OrderStatus.TRANSFER_PENDING);
            orderRepository.save(order);
            return TransferStatus.TRANSFER_FAILED;
        }

        payout.setTransferStatus(TransferStatus.TRANSFER_PENDING);
        payout.setFailureReason(null);
        payoutTransferRepository.save(payout);

        try {
            JSONObject transferRequest = new JSONObject();
            transferRequest.put("account", sellerAccountId);
            transferRequest.put("amount", toPaise(order.getSubtotal()));
            transferRequest.put("currency", firstNonBlank(order.getCurrency(), "INR"));
            transferRequest.put("notes", new JSONObject().put("internalOrderId", order.getId().toString()));

            Transfer transfer = razorpayClient.transfers.create(transferRequest);
            payout.setTransferId(transfer.get("id"));
            payout.setTransferStatus(TransferStatus.TRANSFERRED);
            payout.setFailureReason(null);
            payoutTransferRepository.save(payout);

            order.setStatus(OrderStatus.TRANSFERRED);
            orderRepository.save(order);
            return TransferStatus.TRANSFERRED;
        } catch (RazorpayException ex) {
            payout.setTransferStatus(TransferStatus.TRANSFER_FAILED);
            payout.setFailureReason(ex.getMessage());
            payoutTransferRepository.save(payout);

            order.setStatus(OrderStatus.TRANSFER_PENDING);
            orderRepository.save(order);
            return TransferStatus.TRANSFER_FAILED;
        }
    }

    private void markPaymentFailed(OrderEntity order, String razorpayPaymentId, String reason) {
        order.setStatus(OrderStatus.PAYMENT_FAILED);
        if (!isBlank(razorpayPaymentId)) {
            order.setRazorpayPaymentId(razorpayPaymentId);
        }
        orderRepository.save(order);
        upsertPayment(order, PaymentStatus.FAILED, firstNonBlank(razorpayPaymentId, reason));
    }

    private void upsertPayment(OrderEntity order, PaymentStatus status, String providerRef) {
        Payment payment = paymentRepository.findByOrder(order)
            .orElseGet(() -> Payment.builder()
                .order(order)
                .method(order.getPaymentMethod())
                .amount(order.getSubtotal())
                .build());
        payment.setMethod(order.getPaymentMethod());
        payment.setAmount(order.getSubtotal());
        payment.setStatus(status);
        payment.setProviderRef(providerRef);
        paymentRepository.save(payment);
    }

    private PaymentVerificationResponse buildVerificationResponse(OrderEntity order, TransferStatus transferStatus) {
        return PaymentVerificationResponse.builder()
            .internalOrderId(order.getId().toString())
            .status(order.getStatus().name())
            .razorpayOrderId(order.getRazorpayOrderId())
            .razorpayPaymentId(order.getRazorpayPaymentId())
            .transferStatus(transferStatus.name())
            .build();
    }

    private boolean isPaymentSignatureValid(PaymentVerifyRequest request) {
        try {
            JSONObject options = new JSONObject();
            options.put("razorpay_order_id", request.getRazorpayOrderId());
            options.put("razorpay_payment_id", request.getRazorpayPaymentId());
            options.put("razorpay_signature", request.getRazorpaySignature());
            return Utils.verifyPaymentSignature(options, keySecret);
        } catch (RazorpayException ex) {
            return false;
        }
    }

    private boolean isWebhookSignatureValid(String payload, String signatureHeader) {
        if (isBlank(webhookSecret) || isBlank(signatureHeader) || payload == null) {
            return false;
        }

        try {
            Mac hmac = Mac.getInstance("HmacSHA256");
            hmac.init(new SecretKeySpec(webhookSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] digest = hmac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            String computed = bytesToHex(digest);
            return MessageDigest.isEqual(
                computed.getBytes(StandardCharsets.UTF_8),
                signatureHeader.toLowerCase().getBytes(StandardCharsets.UTF_8)
            );
        } catch (Exception ex) {
            return false;
        }
    }

    private String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    private int toPaise(BigDecimal amount) {
        if (amount == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_AMOUNT", "Amount is required");
        }
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_AMOUNT", "Amount must be greater than zero");
        }

        BigDecimal paise = amount.multiply(BigDecimal.valueOf(100))
            .setScale(0, RoundingMode.HALF_UP);

        if (paise.compareTo(BigDecimal.ONE) < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_AMOUNT", "Amount must be at least 1 paise");
        }
        if (paise.compareTo(BigDecimal.valueOf(Integer.MAX_VALUE)) > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_AMOUNT", "Amount is too large");
        }
        return paise.intValueExact();
    }

    private void ensureRazorpayCredentialsConfigured() {
        if (isBlank(keyId) || isBlank(keySecret)) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "PAYMENT_CONFIG_MISSING",
                "Razorpay credentials are not configured at runtime");
        }
    }

    private UUID parseUuid(String value, String fieldName) {
        try {
            return UUID.fromString(value);
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                "Invalid UUID value for " + fieldName);
        }
    }

    private void validateVerifyPayload(PaymentVerifyRequest request) {
        if (isBlank(request.getInternalOrderId())
            || isBlank(request.getRazorpayOrderId())
            || isBlank(request.getRazorpayPaymentId())
            || isBlank(request.getRazorpaySignature())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                "internalOrderId, razorpay_order_id, razorpay_payment_id and razorpay_signature are required");
        }
    }

    private String firstNonBlank(String primary, String fallback) {
        return !isBlank(primary) ? primary : fallback;
    }

    private Map<String, Object> providerErrorDetails(Exception ex) {
        String message = ex != null ? ex.getMessage() : null;
        return Map.of("providerMessage", message != null ? message : "No message from provider");
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private record CheckoutContext(
        User buyer,
        Cart cart,
        List<BookListing> listings,
        Map<UUID, CartItem> cartItemByListing,
        BigDecimal subtotal,
        BigDecimal totalSavings,
        PaymentMethod paymentMethod
    ) {
    }
}
