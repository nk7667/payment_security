package com.ns.paymentsecurity.service.purchase;

import com.ns.paymentsecurity.api.payments.dto.InitiatePaymentRequest;
import com.ns.paymentsecurity.api.purchases.dto.PurchaseRequest;
import com.ns.paymentsecurity.domain.CheckoutOrder;
import com.ns.paymentsecurity.domain.Purchase;
import com.ns.paymentsecurity.security.UserPrincipal;
import com.ns.paymentsecurity.service.InitiatedTransactionService;
import com.ns.paymentsecurity.service.MoneyUtil;
import com.ns.paymentsecurity.service.PaymentInitiateVerificationService;
import com.ns.paymentsecurity.service.VerifiedSecurePayment;
import com.ns.paymentsecurity.service.account.BankCardService;
import com.ns.paymentsecurity.service.checkout.CheckoutOrderService;
import java.time.Duration;
import java.util.Optional;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.orm.jpa.JpaSystemException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SecurePurchaseWorkflowService {

  private final PurchaseService purchaseService;
  private final PaymentInitiateVerificationService paymentInitiateVerificationService;
  private final InitiatedTransactionService initiatedTransactionService;
  private final BankCardService bankCardService;
  private final CheckoutOrderService checkoutOrderService;

  public SecurePurchaseWorkflowService(
      PurchaseService purchaseService,
      PaymentInitiateVerificationService paymentInitiateVerificationService,
      InitiatedTransactionService initiatedTransactionService,
      BankCardService bankCardService,
      CheckoutOrderService checkoutOrderService) {
    this.purchaseService = purchaseService;
    this.paymentInitiateVerificationService = paymentInitiateVerificationService;
    this.initiatedTransactionService = initiatedTransactionService;
    this.bankCardService = bankCardService;
    this.checkoutOrderService = checkoutOrderService;
  }

  public Purchase executePaidWithCrypto(UserPrincipal p, PurchaseRequest req) {
    int maxAttempts = 5;
    for (int attempt = 1; attempt <= maxAttempts; attempt++) {
      try {
        return executePaidWithCryptoTx(p, req);
      } catch (CannotAcquireLockException | JpaSystemException e) {
        if (!isSqliteBusy(e) || attempt == maxAttempts) {
          throw e;
        }
        sleepQuietly(Duration.ofMillis(40L * attempt));
      }
    }
    throw new IllegalStateException("unreachable");
  }

  @Transactional
  Purchase executePaidWithCryptoTx(UserPrincipal p, PurchaseRequest req) {
    Optional<Purchase> existing =
        purchaseService.findByIdempotencyKeyForUser(p.userId(), req.idempotencyKey());
    if (existing.isPresent()) {
      long amountCents = MoneyUtil.yuanToCents(req.amount());
      PurchaseService.assertIdempotentRequestMatches(
          existing.get(), req.accountId(), req.payee(), req.productId(), amountCents);
      return existing.get();
    }

    InitiatePaymentRequest secure = req.securePayload();
    if (secure == null) {
      throw new IllegalArgumentException("paid_purchase_requires_secure");
    }

    VerifiedSecurePayment verified = paymentInitiateVerificationService.verify(p, secure);

    if (req.checkoutOrderId() == null || req.checkoutOrderId().isBlank()) {
      throw new IllegalArgumentException("checkout_order_required");
    }
    String checkoutId = req.checkoutOrderId().trim();
    if (!checkoutId.equals(verified.orderId())) {
      throw new IllegalArgumentException("checkout_order_crypto_mismatch");
    }

    CheckoutOrder order = checkoutOrderService.requirePendingForUser(checkoutId, p.userId());
    if (order.getAmountCents() != verified.amountCents()) {
      throw new IllegalArgumentException("amount_mismatch");
    }
    if (!order.getPayee().trim().equals(verified.payee().trim())) {
      throw new IllegalArgumentException("payee_mismatch");
    }
    if (req.productId() == null || req.productId().isBlank()) {
      throw new IllegalArgumentException("product_mismatch");
    }
    if (!order.getProductId().equals(req.productId().trim())) {
      throw new IllegalArgumentException("product_mismatch");
    }
    long amountFromYuan = MoneyUtil.yuanToCents(req.amount());
    if (amountFromYuan != order.getAmountCents()) {
      throw new IllegalArgumentException("amount_mismatch");
    }

    bankCardService.assertSensitiveJsonMatchesBoundCard(
        req.accountId(), p.userId(), req.bankCardId(), verified.sensitiveJson());

    Purchase pur =
        purchaseService.purchase(
            p.userId(),
            req.accountId(),
            verified.payee().trim(),
            req.productId(),
            verified.amountCents(),
            req.idempotencyKey());

    checkoutOrderService.markPaidWithPurchase(order.getId(), p.userId(), pur.getId());

    initiatedTransactionService.recordIfAbsent(
        verified.orderId(),
        p.userId(),
        verified.amountCents(),
        verified.payee(),
        verified.sensitiveJson());

    return pur;
  }

  private static boolean isSqliteBusy(Throwable e) {
    String m = e.getMessage();
    return m != null && (m.contains("SQLITE_BUSY") || m.contains("database is locked"));
  }

  private static void sleepQuietly(Duration d) {
    try {
      Thread.sleep(d.toMillis());
    } catch (InterruptedException ie) {
      Thread.currentThread().interrupt();
    }
  }
}

