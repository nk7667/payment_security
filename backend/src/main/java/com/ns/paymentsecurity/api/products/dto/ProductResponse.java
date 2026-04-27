package com.ns.paymentsecurity.api.products.dto;

public record ProductResponse(
    String id, String label, long amountCents, String payee, String amountYuan) {}
