package com.ns.paymentsecurity.api.purchases;

import com.ns.paymentsecurity.api.purchases.dto.PurchaseRequest;
import com.ns.paymentsecurity.api.purchases.dto.PurchaseResponse;
import com.ns.paymentsecurity.api.purchases.dto.RefundRequest;
import com.ns.paymentsecurity.domain.Purchase;
import com.ns.paymentsecurity.security.UserPrincipal;
import com.ns.paymentsecurity.service.MoneyUtil;
import com.ns.paymentsecurity.service.purchase.PurchaseRefundService;
import com.ns.paymentsecurity.service.purchase.PurchaseService;
import com.ns.paymentsecurity.service.purchase.SecurePurchaseWorkflowService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/purchases")
public class PurchaseController {

  private final PurchaseService purchaseService;
  private final PurchaseRefundService purchaseRefundService;
  private final SecurePurchaseWorkflowService securePurchaseWorkflowService;

  public PurchaseController(
      PurchaseService purchaseService,
      PurchaseRefundService purchaseRefundService,
      SecurePurchaseWorkflowService securePurchaseWorkflowService) {
    this.purchaseService = purchaseService;
    this.purchaseRefundService = purchaseRefundService;
    this.securePurchaseWorkflowService = securePurchaseWorkflowService;
  }

  @GetMapping
  public List<PurchaseResponse> list(Authentication authentication) {
    if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal p)) {
      throw new IllegalArgumentException("unauthorized");
    }
    return purchaseService.listForUser(p.userId()).stream().map(PurchaseController::toResponse).toList();
  }

  @PostMapping("/{purchaseId}/refund")
  public PurchaseResponse refund(
      Authentication authentication,
      @PathVariable String purchaseId,
      @Valid @RequestBody RefundRequest req) {
    if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal p)) {
      throw new IllegalArgumentException("unauthorized");
    }
    Purchase pur = purchaseRefundService.refund(purchaseId, p.userId(), req.idempotencyKey());
    return toResponse(pur);
  }

  @PostMapping
  public PurchaseResponse purchase(Authentication authentication, @Valid @RequestBody PurchaseRequest req) {
    if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal p)) {
      throw new IllegalArgumentException("unauthorized");
    }

    long amountCents = MoneyUtil.yuanToCents(req.amount());

    if (amountCents <= 0) {
      throw new IllegalArgumentException("amount_must_be_positive");
    }

    if (req.securePayload() == null) {
      throw new IllegalArgumentException("paid_purchase_requires_secure");
    }
    if (req.bankCardId() == null || req.bankCardId().isBlank()) {
      throw new IllegalArgumentException("bank_card_required");
    }

    Purchase pur = securePurchaseWorkflowService.executePaidWithCrypto(p, req);
    return toResponse(pur);
  }

  private static PurchaseResponse toResponse(Purchase pur) {
    return new PurchaseResponse(
        pur.getId(), pur.getStatus(), pur.getPayee(), pur.getAmountCents(), pur.getTransferId());
  }
}
