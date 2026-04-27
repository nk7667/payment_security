package com.ns.paymentsecurity.api.accounts.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateAccountRequest(
    @NotBlank @Size(min = 1, max = 128) String name,
    // yuan string, e.g. "0.01"
    @NotBlank @Size(min = 1, max = 64) String initialAmount) {}

