package com.bookswap.service;

import com.bookswap.dto.checkout.CheckoutRequest;
import com.bookswap.dto.checkout.CheckoutResponse;
import com.bookswap.entity.BookListing;
import com.bookswap.entity.Cart;
import com.bookswap.entity.CartItem;
import com.bookswap.entity.OrderEntity;
import com.bookswap.entity.OrderItem;
import com.bookswap.entity.Payment;
import com.bookswap.entity.User;
import com.bookswap.enums.ListingStatus;
import com.bookswap.enums.OrderStatus;
import com.bookswap.enums.PaymentMethod;
import com.bookswap.enums.PaymentStatus;
import com.bookswap.exception.ContractApiException;
import com.bookswap.exception.ResourceNotFoundException;
import com.bookswap.repository.BookListingRepository;
import com.bookswap.repository.CartRepository;
import com.bookswap.repository.OrderRepository;
import com.bookswap.repository.PaymentRepository;
import com.bookswap.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CheckoutService {

    private final CartRepository cartRepository;
    private final BookListingRepository bookListingRepository;
    private final UserRepository userRepository;
    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;

    @Transactional
    public CheckoutResponse checkout(CheckoutRequest request, String buyerEmail) {
        User buyer = userRepository.findByEmailIgnoreCase(buyerEmail)
            .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + buyerEmail));

        Cart cart = cartRepository.findByBuyer(buyer)
            .orElseThrow(() -> new ContractApiException(HttpStatus.CONFLICT, "CHECKOUT_EMPTY_CART",
                "Cart is empty", null));
        if (cart.getItems().isEmpty()) {
            throw new ContractApiException(HttpStatus.CONFLICT, "CHECKOUT_EMPTY_CART", "Cart is empty", null);
        }

        UUID requestedSellerId = parseUuid(request.getSellerId(), "sellerId");
        if (!cart.getSeller().getId().equals(requestedSellerId)) {
            throw new ContractApiException(HttpStatus.CONFLICT, "CART_SELLER_MISMATCH",
                "Cart seller does not match checkout seller", null);
        }

        List<UUID> requestedListingIds = request.getItems().stream()
            .map(item -> parseUuid(item.getListingId(), "listingId"))
            .toList();

        Set<UUID> uniqueRequested = new HashSet<>(requestedListingIds);
        if (uniqueRequested.size() != requestedListingIds.size()) {
            throw new ContractApiException(HttpStatus.CONFLICT, "CART_DUPLICATE_ITEM",
                "Duplicate listing in checkout request", null);
        }

        Set<UUID> cartListingIds = cart.getItems().stream()
            .map(cartItem -> cartItem.getListing().getId())
            .collect(Collectors.toSet());
        if (!cartListingIds.equals(uniqueRequested)) {
            throw new ContractApiException(HttpStatus.CONFLICT, "CHECKOUT_CART_MISMATCH",
                "Checkout items must match current cart items", null);
        }

        List<BookListing> listings = bookListingRepository.findAllById(requestedListingIds);
        if (listings.size() != requestedListingIds.size()) {
            throw new ContractApiException(HttpStatus.CONFLICT, "LISTING_NOT_FOUND",
                "One or more listings were not found", null);
        }

        for (BookListing listing : listings) {
            if (listing.getStatus() != ListingStatus.ACTIVE) {
                throw new ContractApiException(HttpStatus.CONFLICT, "LISTING_NOT_ACTIVE",
                    "One or more listings are no longer active", Map.of("listingId", listing.getId().toString()));
            }
            if (!listing.getSeller().getId().equals(requestedSellerId)) {
                throw new ContractApiException(HttpStatus.CONFLICT, "CART_SELLER_MISMATCH",
                    "Listings must belong to one seller", null);
            }
            if (listing.getSeller().getId().equals(buyer.getId())) {
                throw new ContractApiException(HttpStatus.FORBIDDEN, "CHECKOUT_SELF_PURCHASE_NOT_ALLOWED",
                    "Buyer cannot checkout their own listing", null);
            }
        }

        Map<UUID, CartItem> cartItemByListing = cart.getItems().stream()
            .collect(Collectors.toMap(item -> item.getListing().getId(), Function.identity()));
        for (BookListing listing : listings) {
            CartItem cartItem = cartItemByListing.get(listing.getId());
            if (cartItem.getUnitPriceSnapshot().compareTo(listing.getPrice()) != 0
                || cartItem.getOriginalPriceSnapshot().compareTo(listing.getOriginalPrice()) != 0) {
                throw new ContractApiException(HttpStatus.CONFLICT, "CHECKOUT_PRICE_CHANGED",
                    "Price changed for one or more listings", Map.of("listingId", listing.getId().toString()));
            }
        }

        BigDecimal subtotal = listings.stream()
            .map(BookListing::getPrice)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalSavings = listings.stream()
            .map(listing -> listing.getOriginalPrice().subtract(listing.getPrice()))
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        PaymentDecision paymentDecision = processPayment(request.getPayment(), cart.getSeller());

        OrderEntity order = OrderEntity.builder()
            .buyer(buyer)
            .seller(cart.getSeller())
            .sellerNameSnapshot(cart.getSeller().getName())
            .sellerUniversitySnapshot(cart.getSeller().getUniversity())
            .paymentMethod(request.getPayment().getMethod())
            .status(paymentDecision.orderStatus())
            .subtotal(subtotal)
            .currency("INR")
            .totalSavings(totalSavings)
            .pickupLocation(request.getDelivery().getPickupLocation())
            .dropLocation(request.getDelivery().getDropLocation())
            .build();

        List<OrderItem> orderItems = listings.stream()
            .map(listing -> OrderItem.builder()
                .order(order)
                .listing(listing)
                .listingIdSnapshot(listing.getId())
                .titleSnapshot(listing.getTitle())
                .authorSnapshot(listing.getAuthor())
                .subjectSnapshot(listing.getSubject())
                .imageUrlSnapshot(listing.getImageUrl())
                .finalPrice(cartItemByListing.get(listing.getId()).getUnitPriceSnapshot())
                .originalPrice(cartItemByListing.get(listing.getId()).getOriginalPriceSnapshot())
                .build())
            .toList();
        order.setItems(new ArrayList<>(orderItems));
        OrderEntity savedOrder = orderRepository.save(order);

        Payment payment = Payment.builder()
            .order(savedOrder)
            .method(request.getPayment().getMethod())
            .status(paymentDecision.paymentStatus())
            .providerRef(UUID.randomUUID().toString())
            .amount(subtotal)
            .build();
        paymentRepository.save(payment);

        if (savedOrder.getStatus() != OrderStatus.FAILED) {
            listings.forEach(listing -> listing.setStatus(ListingStatus.SOLD));
            bookListingRepository.saveAll(listings);
            cartRepository.delete(cart);
        }

        return CheckoutResponse.builder()
            .orderId(savedOrder.getId().toString())
            .status(savedOrder.getStatus().name())
            .message(paymentDecision.message())
            .orderedAt(savedOrder.getOrderedAt())
            .pickupLocation(savedOrder.getPickupLocation())
            .dropLocation(savedOrder.getDropLocation())
            .items(savedOrder.getItems().stream()
                .map(item -> CheckoutResponse.CheckoutLineItemSummary.builder()
                    .listingId(item.getListingIdSnapshot().toString())
                    .title(item.getTitleSnapshot())
                    .priceAtPurchase(item.getFinalPrice())
                    .originalPriceAtPurchase(item.getOriginalPrice())
                    .build())
                .toList())
            .build();
    }

    private PaymentDecision processPayment(CheckoutRequest.PaymentRequest payment, User seller) {
        if (payment.getMethod() == null) {
            throw new ContractApiException(HttpStatus.BAD_REQUEST, "PAYMENT_VALIDATION_FAILED",
                "Payment method is required", null);
        }

        PaymentMethod method = payment.getMethod();
        return switch (method) {
            case CARD -> {
                if (isBlank(payment.getCardHolder()) || !isLast4(payment.getCardNumberLast4())) {
                    throw new ContractApiException(HttpStatus.BAD_REQUEST, "PAYMENT_VALIDATION_FAILED",
                        "cardHolder and cardNumberLast4 are required for CARD payment", null);
                }
                yield new PaymentDecision(PaymentStatus.SUCCESS, OrderStatus.PLACED,
                    "Order placed successfully with card payment");
            }
            case UPI -> {
                String requestedUpiId = normalize(payment.getUpiId());
                String sellerUpiId = normalize(seller.getUpiId());
                String effectiveUpiId = requestedUpiId != null ? requestedUpiId : sellerUpiId;

                if (!isBlank(requestedUpiId) && !isValidUpiId(requestedUpiId)) {
                    throw new ContractApiException(HttpStatus.BAD_REQUEST, "PAYMENT_VALIDATION_FAILED",
                        "upiId in payment request is invalid", null);
                }
                if (isBlank(effectiveUpiId) || !isValidUpiId(effectiveUpiId)) {
                    throw new ContractApiException(HttpStatus.BAD_REQUEST, "PAYMENT_VALIDATION_FAILED",
                        "Valid seller upiId is required for UPI payment",
                        Map.of("sellerId", seller.getId().toString()));
                }
                yield new PaymentDecision(PaymentStatus.SUCCESS, OrderStatus.PLACED,
                    "Order placed successfully with UPI payment");
            }
            case CASH -> new PaymentDecision(PaymentStatus.PENDING, OrderStatus.PENDING,
                "Order created with cash payment pending");
        };
    }

    private UUID parseUuid(String value, String fieldName) {
        try {
            return UUID.fromString(value);
        } catch (Exception ex) {
            throw new ContractApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                "Invalid UUID value for " + fieldName, null);
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private boolean isLast4(String value) {
        String normalized = normalize(value);
        return normalized != null && normalized.matches("\\d{4}");
    }

    private boolean isValidUpiId(String value) {
        String normalized = normalize(value);
        return normalized != null && normalized.matches("^[a-zA-Z0-9._-]{2,}@[a-zA-Z]{2,}$");
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private record PaymentDecision(PaymentStatus paymentStatus, OrderStatus orderStatus, String message) {
    }
}
