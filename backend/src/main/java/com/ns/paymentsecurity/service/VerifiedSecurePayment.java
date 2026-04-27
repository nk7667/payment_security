package com.ns.paymentsecurity.service;

/**
 * Result of verifying an {@link com.ns.paymentsecurity.api.payments.dto.InitiatePaymentRequest}
 * (nonce, kid, HMAC, RSA unwrap, AES-GCM). Immutable snapshot for downstream ledger / audit.
 */
public record VerifiedSecurePayment(
    String orderId, long amountCents, String payee, String sensitiveJson) {}
