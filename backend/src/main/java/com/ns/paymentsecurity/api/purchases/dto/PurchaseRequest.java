package com.ns.paymentsecurity.api.purchases.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.ns.paymentsecurity.api.payments.dto.InitiatePaymentRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PurchaseRequest(
    @NotBlank @Size(min = 1, max = 64) String accountId,
    @NotBlank @Size(min = 1, max = 128) String payee,
    /** Yuan string, min 0.00; must match signed cents when {@code secure} is present. */
    @NotBlank @Size(min = 1, max = 64) String amount,
    @NotBlank @Size(min = 8, max = 128) String idempotencyKey,
    @Size(max = 64) String productId,
    /**
     * When {@code secure} is present: bound bank card id for this wallet; decrypted {@code cardNo}
     * must match the stored PAN.
     */
    @Size(max = 64) String bankCardId,
    /**
     * Paid purchases: id from {@code POST /api/orders}; must equal {@code secure.orderId} and match
     * server-side amount/payee.
     */
    @Size(max = 64) String checkoutOrderId,
    /**
     * When set, server verifies HMAC/nonce/RSA/AES-GCM first, then performs the same wallet debit as
     * a plain purchase. Omit for balance-only (no crypto) flow.
     *
     * <p>JSON 主键 {@code paymentProof}，别名 {@code secure}（与前端历史字段一致）。
     */
    @JsonProperty("paymentProof")
    @JsonAlias({"secure"})
    @Valid
    InitiatePaymentRequest securePayload) {}
