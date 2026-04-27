package com.ns.paymentsecurity.api.orders.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateOrderRequest(@NotBlank @Size(max = 64) String productId) {}
