package com.ns.paymentsecurity.api.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
    @NotBlank
    @Size(min = 3, max = 64)
    @Pattern(regexp = "^[a-zA-Z0-9_]{3,64}$", message = "username_invalid")
    String username,
    @NotBlank @Size(min = 8, max = 128) String password,
    @NotBlank @Size(min = 10, max = 1000) String deviceInfo) {}

