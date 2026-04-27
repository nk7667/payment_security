package com.ns.paymentsecurity.api.orders.dto;

import java.time.Instant;

public record OrderCreatedResponse(
    String orderId,
    String productId,
    long amountCents,
    String payee,
    String amountYuan,
    Instant expiresAt) {}
