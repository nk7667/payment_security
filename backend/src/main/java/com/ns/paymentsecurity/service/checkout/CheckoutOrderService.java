package com.ns.paymentsecurity.service.checkout;

import com.ns.paymentsecurity.domain.CheckoutOrder;
import com.ns.paymentsecurity.domain.Product;
import com.ns.paymentsecurity.repo.CheckoutOrderRepository;
import com.ns.paymentsecurity.service.catalog.ProductService;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CheckoutOrderService {

  private static final Duration TTL = Duration.ofMinutes(30);

  private final CheckoutOrderRepository checkoutOrderRepository;
  private final ProductService productService;

  public CheckoutOrderService(
      CheckoutOrderRepository checkoutOrderRepository, ProductService productService) {
    this.checkoutOrderRepository = checkoutOrderRepository;
    this.productService = productService;
  }

  @Transactional
  public CheckoutOrder createOrder(String userId, String productId) {
    Product product =
        productService
            .findById(productId)
            .orElseThrow(() -> new IllegalArgumentException("product_unknown"));
    CheckoutOrder o = new CheckoutOrder();
    o.setId(UUID.randomUUID().toString());
    o.setUserId(userId);
    o.setProductId(product.getId());
    o.setAmountCents(product.getAmountCents());
    o.setPayee(product.getPayee());
    o.setStatus("PENDING");
    Instant now = Instant.now();
    o.setCreatedAt(now);
    o.setExpiresAt(now.plus(TTL));
    return checkoutOrderRepository.save(o);
  }

  @Transactional(readOnly = true)
  public CheckoutOrder requirePendingForUser(String orderId, String userId) {
    CheckoutOrder o =
        checkoutOrderRepository
            .findByIdAndUserId(orderId, userId)
            .orElseThrow(() -> new IllegalArgumentException("checkout_order_not_found"));
    if (!"PENDING".equals(o.getStatus())) {
      throw new IllegalArgumentException("checkout_order_already_used");
    }
    if (o.getExpiresAt().isBefore(Instant.now())) {
      throw new IllegalArgumentException("checkout_order_expired");
    }
    return o;
  }

  @Transactional(readOnly = true)
  public java.util.List<CheckoutOrder> listForUser(String userId) {
    return checkoutOrderRepository.findByUserIdOrderByCreatedAtDesc(userId);
  }

  @Transactional(readOnly = true)
  public CheckoutOrder getForUser(String orderId, String userId) {
    return checkoutOrderRepository
        .findByIdAndUserId(orderId, userId)
        .orElseThrow(() -> new IllegalArgumentException("checkout_order_not_found"));
  }

  /** 支付成功后：PAID + 关联业务购买单 id。 */
  @Transactional
  public void markPaidWithPurchase(String orderId, String userId, String purchaseId) {
    CheckoutOrder o =
        checkoutOrderRepository
            .findByIdAndUserId(orderId, userId)
            .orElseThrow(() -> new IllegalArgumentException("checkout_order_not_found"));
    if (!"PENDING".equals(o.getStatus())) {
      throw new IllegalArgumentException("checkout_order_already_used");
    }
    o.setStatus("PAID");
    o.setPurchaseId(purchaseId);
    checkoutOrderRepository.save(o);
  }
}

