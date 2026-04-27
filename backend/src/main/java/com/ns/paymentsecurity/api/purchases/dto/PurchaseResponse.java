package com.ns.paymentsecurity.api.purchases.dto;

public record PurchaseResponse(
    String purchaseId,
    String status,
    String payee,
    long amountCents,
    String transferId) {}
