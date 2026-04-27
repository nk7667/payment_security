package com.ns.paymentsecurity.api.transfers.dto;

public record TransferResponse(String transferId, String status, long amountCents) {}

