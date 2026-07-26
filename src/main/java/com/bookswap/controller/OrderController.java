package com.bookswap.controller;

import com.bookswap.dto.order.MyOrderResponse;
import com.bookswap.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
@Tag(name = "Orders", description = "Order history APIs")
public class OrderController {

    private final OrderService orderService;

    @GetMapping("/my")
    @Operation(summary = "Get current buyer order history",
        security = @SecurityRequirement(name = "Bearer Authentication"))
    public ResponseEntity<List<MyOrderResponse>> getMyOrders(
        @AuthenticationPrincipal UserDetails userDetails
    ) {
        return ResponseEntity.ok(orderService.getMyOrders(userDetails.getUsername()));
    }
}
