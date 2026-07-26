package com.bookswap.dto;
import lombok.Data;
@Data
public class CreateOrderRequest {

    private double amount;

    private String currency = "INR";
}