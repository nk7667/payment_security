package com.ns.paymentsecurity.api.inventory.dto;

public record InventoryItemResponse(
    String purchaseId,
    String productId,
    String productLabel,
    String payee,
    long amountCents,
    String amountYuan,
    String status,
    String purchasedAt) {}

