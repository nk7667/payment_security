package com.ns.paymentsecurity.api.accounts.dto;

import java.util.List;

public record AccountCreatedResponse(
    String id, String name, long balanceCents, List<BankCardSummaryResponse> bankCards) {}
