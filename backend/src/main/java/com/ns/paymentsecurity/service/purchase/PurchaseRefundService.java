package com.ns.paymentsecurity.service.purchase;

import com.ns.paymentsecurity.domain.CheckoutOrder;
import com.ns.paymentsecurity.domain.Purchase;
import com.ns.paymentsecurity.domain.SystemAccounts;
import com.ns.paymentsecurity.repo.CheckoutOrderRepository;
import com.ns.paymentsecurity.repo.PurchaseRepository;
import com.ns.paymentsecurity.service.ledger.TransferService;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PurchaseRefundService {

  private final PurchaseRepository purchaseRepository;
  private final CheckoutOrderRepository checkoutOrderRepository;
  private final TransferService transferService;

  public PurchaseRefundService(
      PurchaseRepository purchaseRepository,
      CheckoutOrderRepository checkoutOrderRepository,
      TransferService transferService) {
    this.purchaseRepository = purchaseRepository;
    this.checkoutOrderRepository = checkoutOrderRepository;
    this.transferService = transferService;
  }

  /**
   * 原路退回用户钱包（商户池 → 购买时扣款账户）。幂等键为退款专用，勿与购买幂等键混用。
   */
  @Transactional
  public Purchase refund(String purchaseId, String userId, String idempotencyKey) {
    if (idempotencyKey == null || idempotencyKey.isBlank()) {
      throw new IllegalArgumentException("idempotency_key_required");
    }
    Purchase p =
        purchaseRepository
            .findByIdAndUserId(purchaseId, userId)
            .orElseThrow(() -> new IllegalArgumentException("purchase_not_found"));
    if ("REFUNDED".equals(p.getStatus())) {
      return p;
    }
    if (!"COMPLETED".equals(p.getStatus())) {
      throw new IllegalArgumentException("purchase_not_refundable");
    }
    String transferKey = "refund:" + purchaseId + ":" + idempotencyKey.trim();
    transferService.transfer(
        SystemAccounts.MERCHANT_POOL_ACCOUNT_ID, p.getAccountId(), p.getAmountCents(), transferKey);
    p.setStatus("REFUNDED");
    purchaseRepository.save(p);
    Optional<CheckoutOrder> linked = checkoutOrderRepository.findByPurchaseId(purchaseId);
    linked.ifPresent(
        o -> {
          o.setStatus("REFUNDED");
          checkoutOrderRepository.save(o);
        });
    return p;
  }
}

