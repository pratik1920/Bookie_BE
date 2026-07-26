package com.bookswap.service;

import com.bookswap.dto.cart.AddCartItemRequest;
import com.bookswap.dto.cart.CartItemResponse;
import com.bookswap.dto.cart.CartResponse;
import com.bookswap.entity.BookListing;
import com.bookswap.entity.Cart;
import com.bookswap.entity.CartItem;
import com.bookswap.entity.User;
import com.bookswap.enums.ListingStatus;
import com.bookswap.exception.ContractApiException;
import com.bookswap.exception.ResourceNotFoundException;
import com.bookswap.repository.BookListingRepository;
import com.bookswap.repository.CartRepository;
import com.bookswap.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CartService {

    private final CartRepository cartRepository;
    private final BookListingRepository bookListingRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public CartResponse getCart(String buyerEmail) {
        User buyer = loadBuyer(buyerEmail);
        return cartRepository.findByBuyer(buyer)
            .map(this::toCartResponse)
            .orElseGet(this::emptyCart);
    }

    @Transactional
    public CartResponse addItem(String buyerEmail, AddCartItemRequest request) {
        User buyer = loadBuyer(buyerEmail);
        UUID listingId = parseUuid(request.getListingId(), "listingId");

        BookListing listing = bookListingRepository.findById(listingId)
            .orElseThrow(() -> new ContractApiException(HttpStatus.NOT_FOUND, "LISTING_NOT_FOUND",
                "Listing not found", null));

        if (listing.getStatus() != ListingStatus.ACTIVE) {
            throw new ContractApiException(HttpStatus.CONFLICT, "LISTING_NOT_ACTIVE",
                "Listing is not active", null);
        }

        Cart cart = cartRepository.findByBuyer(buyer).orElseGet(() -> Cart.builder()
            .buyer(buyer)
            .seller(listing.getSeller())
            .build());

        if (!cart.getItems().isEmpty() && !cart.getSeller().getId().equals(listing.getSeller().getId())) {
            throw new ContractApiException(HttpStatus.CONFLICT, "CART_SELLER_MISMATCH",
                "Cart already contains items from another seller", null);
        }

        boolean alreadyExists = cart.getItems().stream()
            .anyMatch(item -> item.getListing().getId().equals(listing.getId()));
        if (alreadyExists) {
            throw new ContractApiException(HttpStatus.CONFLICT, "CART_DUPLICATE_ITEM",
                "Listing already exists in cart", null);
        }

        CartItem item = CartItem.builder()
            .cart(cart)
            .listing(listing)
            .unitPriceSnapshot(listing.getPrice())
            .originalPriceSnapshot(listing.getOriginalPrice())
            .build();
        cart.getItems().add(item);

        Cart saved = cartRepository.save(cart);
        return toCartResponse(saved);
    }

    @Transactional
    public void removeItem(String buyerEmail, String listingIdValue) {
        User buyer = loadBuyer(buyerEmail);
        UUID listingId = parseUuid(listingIdValue, "listingId");

        Optional<Cart> optionalCart = cartRepository.findByBuyer(buyer);
        if (optionalCart.isEmpty()) {
            return;
        }

        Cart cart = optionalCart.get();
        boolean removed = cart.getItems().removeIf(item -> item.getListing().getId().equals(listingId));
        if (!removed) {
            return;
        }

        if (cart.getItems().isEmpty()) {
            cartRepository.delete(cart);
        } else {
            cartRepository.save(cart);
        }
    }

    @Transactional
    public void clearCart(String buyerEmail) {
        User buyer = loadBuyer(buyerEmail);
        cartRepository.findByBuyer(buyer).ifPresent(cartRepository::delete);
    }

    private User loadBuyer(String buyerEmail) {
        return userRepository.findByEmailIgnoreCase(buyerEmail)
            .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + buyerEmail));
    }

    private UUID parseUuid(String value, String fieldName) {
        try {
            return UUID.fromString(value);
        } catch (Exception ex) {
            throw new ContractApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                "Invalid UUID value for " + fieldName, null);
        }
    }

    private CartResponse toCartResponse(Cart cart) {
        List<CartItemResponse> items = cart.getItems().stream()
            .map(item -> CartItemResponse.builder()
                .listingId(item.getListing().getId().toString())
                .title(item.getListing().getTitle())
                .author(item.getListing().getAuthor())
                .subject(item.getListing().getSubject())
                .price(item.getListing().getPrice())
                .originalPrice(item.getListing().getOriginalPrice())
                .imageUrl(item.getListing().getImageUrl())
                .pickupLocation(item.getListing().getPickupLocation())
                .build())
            .toList();

        BigDecimal subtotal = items.stream()
            .map(CartItemResponse::getPrice)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalSavings = items.stream()
            .map(item -> item.getOriginalPrice().subtract(item.getPrice()))
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        return CartResponse.builder()
            .sellerId(cart.getSeller().getId().toString())
            .sellerName(cart.getSeller().getName())
            .sellerUniversity(cart.getSeller().getUniversity())
            .items(items)
            .totalItems(items.size())
            .subtotal(subtotal)
            .totalSavings(totalSavings)
            .build();
    }

    private CartResponse emptyCart() {
        return CartResponse.builder()
            .sellerId(null)
            .sellerName(null)
            .sellerUniversity(null)
            .items(List.of())
            .totalItems(0)
            .subtotal(BigDecimal.ZERO)
            .totalSavings(BigDecimal.ZERO)
            .build();
    }
}

