package com.ns.paymentsecurity.security;

public record UserPrincipal(String userId, String username, String deviceFingerprint) {}

