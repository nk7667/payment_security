package com.ns.paymentsecurity.api.orders.dto;

import com.ns.paymentsecurity.domain.CheckoutOrder;
import com.ns.paymentsecurity.service.MoneyUtil;
import java.time.Instant;

public record CheckoutOrderResponse(
    String orderId,
    String productId,
    long amountCents,
    String payee,
    String amountYuan,
    String status,
    Instant createdAt,
    Instant expiresAt,
    String purchaseId) {

  public static CheckoutOrderResponse from(CheckoutOrder o) {
    return new CheckoutOrderResponse(
        o.getId(),
        o.getProductId(),
        o.getAmountCents(),
        o.getPayee(),
        MoneyUtil.centsToYuanString(o.getAmountCents()),
        normalizeStatus(o.getStatus()),
        o.getCreatedAt(),
        o.getExpiresAt(),
        o.getPurchaseId());
  }

  /** 兼容历史库中 {@code CONSUMED} 状态。 */
  private static String normalizeStatus(String raw) {
    if ("CONSUMED".equals(raw)) {
      return "PAID";
    }
    return raw;
  }
}
