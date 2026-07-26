package com.bookswap.controller;

import com.bookswap.dto.cart.AddCartItemRequest;
import com.bookswap.dto.cart.CartResponse;
import com.bookswap.service.CartService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/cart")
@RequiredArgsConstructor
@Tag(name = "Cart", description = "Buyer cart APIs")
public class CartController {

    private final CartService cartService;

    @GetMapping
    @Operation(summary = "Get current user cart", security = @SecurityRequirement(name = "Bearer Authentication"))
    public ResponseEntity<CartResponse> getCart(@AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(cartService.getCart(userDetails.getUsername()));
    }

    @PostMapping("/items")
    @Operation(summary = "Add listing to cart", security = @SecurityRequirement(name = "Bearer Authentication"))
    public ResponseEntity<CartResponse> addItem(
        @AuthenticationPrincipal UserDetails userDetails,
        @Valid @RequestBody AddCartItemRequest request
    ) {
        return ResponseEntity.ok(cartService.addItem(userDetails.getUsername(), request));
    }

    @DeleteMapping("/items/{listingId}")
    @Operation(summary = "Remove listing from cart", security = @SecurityRequirement(name = "Bearer Authentication"))
    public ResponseEntity<Void> removeItem(
        @AuthenticationPrincipal UserDetails userDetails,
        @PathVariable String listingId
    ) {
        cartService.removeItem(userDetails.getUsername(), listingId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping
    @Operation(summary = "Clear cart", security = @SecurityRequirement(name = "Bearer Authentication"))
    public ResponseEntity<Void> clearCart(@AuthenticationPrincipal UserDetails userDetails) {
        cartService.clearCart(userDetails.getUsername());
        return ResponseEntity.noContent().build();
    }
}

