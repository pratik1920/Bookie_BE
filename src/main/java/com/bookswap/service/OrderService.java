package com.bookswap.service;

import com.bookswap.dto.order.MyOrderResponse;
import com.bookswap.entity.OrderEntity;
import com.bookswap.entity.OrderItem;
import com.bookswap.entity.User;
import com.bookswap.exception.ResourceNotFoundException;
import com.bookswap.repository.OrderRepository;
import com.bookswap.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final UserRepository userRepository;

    public List<MyOrderResponse> getMyOrders(String buyerEmail) {
        User buyer = userRepository.findByEmailIgnoreCase(buyerEmail)
            .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + buyerEmail));

        List<OrderEntity> orders = orderRepository.findByBuyerOrderByOrderedAtDesc(buyer);
        return orders.stream()
            .map(this::toResponse)
            .toList();
    }

    private MyOrderResponse toResponse(OrderEntity order) {
        List<MyOrderResponse.MyOrderItemResponse> items = order.getItems().stream()
            .map(this::toItemResponse)
            .toList();

        return MyOrderResponse.builder()
            .orderId(order.getId().toString())
            .buyerId(order.getBuyer().getId().toString())
            .sellerId(order.getSeller().getId().toString())
            .sellerName(firstNonBlank(order.getSellerNameSnapshot(), order.getSeller().getName()))
            .sellerUniversity(firstNonBlank(order.getSellerUniversitySnapshot(), order.getSeller().getUniversity()))
            .paymentMethod(order.getPaymentMethod() != null ? order.getPaymentMethod().name() : null)
            .amount(order.getSubtotal())
            .currency(order.getCurrency())
            .totalAmount(order.getSubtotal())
            .totalSavings(order.getTotalSavings())
            .pickupLocation(order.getPickupLocation())
            .dropLocation(order.getDropLocation())
            .orderedAt(order.getOrderedAt())
            .status(order.getStatus().name())
            .items(items)
            .build();
    }

    private MyOrderResponse.MyOrderItemResponse toItemResponse(OrderItem item) {
        return MyOrderResponse.MyOrderItemResponse.builder()
            .listingId(item.getListingIdSnapshot() != null
                ? item.getListingIdSnapshot().toString()
                : item.getListing() != null ? item.getListing().getId().toString() : null)
            .title(firstNonBlank(item.getTitleSnapshot(), item.getListing() != null ? item.getListing().getTitle() : null))
            .author(firstNonBlank(item.getAuthorSnapshot(), item.getListing() != null ? item.getListing().getAuthor() : null))
            .subject(firstNonBlank(item.getSubjectSnapshot(), item.getListing() != null ? item.getListing().getSubject() : null))
            .imageUrl(item.getImageUrlSnapshot())
            .priceAtPurchase(item.getFinalPrice())
            .originalPriceAtPurchase(item.getOriginalPrice())
            .build();
    }

    private String firstNonBlank(String primary, String fallback) {
        if (primary != null && !primary.isBlank()) {
            return primary;
        }
        return fallback;
    }
}
