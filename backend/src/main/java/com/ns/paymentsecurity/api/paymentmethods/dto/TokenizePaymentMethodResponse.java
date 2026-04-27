package com.ns.paymentsecurity.api.paymentmethods.dto;

public record TokenizePaymentMethodResponse(String token, String last4, String mask) {}

