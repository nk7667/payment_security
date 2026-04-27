package com.ns.paymentsecurity.api.purchases.dto;

import jakarta.validation.constraints.NotBlank;

public record RefundRequest(@NotBlank String idempotencyKey) {}
