package com.ns.paymentsecurity.api.payments.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record InitiatePaymentRequest(
    @NotBlank @Size(min = 10, max = 64) String orderId,
    @Min(1) long amountCents,
    @NotBlank @Size(max = 128) String payee,
    long timestamp,
    @NotBlank @Size(min = 16, max = 128) String nonce,
    @NotBlank @Size(min = 10, max = 64) String kid,
    @NotBlank String signature,
    @NotNull @Valid EncryptedFields encryptedFields) {}

