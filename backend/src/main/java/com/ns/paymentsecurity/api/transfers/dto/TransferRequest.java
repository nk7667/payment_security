package com.ns.paymentsecurity.api.transfers.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TransferRequest(
    @NotBlank @Size(min = 1, max = 64) String fromAccountId,
    @NotBlank @Size(min = 1, max = 64) String toAccountId,
    // yuan string, e.g. "12.34"
    @NotBlank @Size(min = 1, max = 64) String amount,
    @NotBlank @Size(min = 8, max = 128) String idempotencyKey) {}

