package com.ns.paymentsecurity.api.auth.dto;

public record TokenResponse(
    String accessToken,
    String refreshToken,
    long accessExpiresInSeconds,
    long refreshExpiresInSeconds,
    String txKid,
    String txHmacKeyB64Url) {}

