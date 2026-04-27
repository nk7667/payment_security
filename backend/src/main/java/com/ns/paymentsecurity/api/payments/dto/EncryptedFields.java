package com.ns.paymentsecurity.api.payments.dto;

import jakarta.validation.constraints.NotBlank;

public record EncryptedFields(
    @NotBlank String encryptedKeyB64,
    @NotBlank String ivB64,
    @NotBlank String ciphertextB64,
    String aad) {}

