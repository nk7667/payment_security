package com.ns.paymentsecurity.api.orders;

import com.ns.paymentsecurity.api.orders.dto.CheckoutOrderResponse;
import com.ns.paymentsecurity.api.orders.dto.CreateOrderRequest;
import com.ns.paymentsecurity.api.orders.dto.OrderCreatedResponse;
import com.ns.paymentsecurity.domain.CheckoutOrder;
import com.ns.paymentsecurity.security.UserPrincipal;
import com.ns.paymentsecurity.service.MoneyUtil;
import com.ns.paymentsecurity.service.checkout.CheckoutOrderService;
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
@RequestMapping("/api/orders")
public class OrderController {

  private final CheckoutOrderService checkoutOrderService;

  public OrderController(CheckoutOrderService checkoutOrderService) {
    this.checkoutOrderService = checkoutOrderService;
  }

  @GetMapping
  public List<CheckoutOrderResponse> list(Authentication authentication) {
    if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal p)) {
      throw new IllegalArgumentException("unauthorized");
    }
    return checkoutOrderService.listForUser(p.userId()).stream()
        .map(CheckoutOrderResponse::from)
        .toList();
  }

  @GetMapping("/{orderId}")
  public CheckoutOrderResponse get(Authentication authentication, @PathVariable String orderId) {
    if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal p)) {
      throw new IllegalArgumentException("unauthorized");
    }
    return CheckoutOrderResponse.from(checkoutOrderService.getForUser(orderId, p.userId()));
  }

  @PostMapping
  public OrderCreatedResponse create(Authentication authentication, @Valid @RequestBody CreateOrderRequest req) {
    if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal p)) {
      throw new IllegalArgumentException("unauthorized");
    }
    CheckoutOrder o = checkoutOrderService.createOrder(p.userId(), req.productId());
    return new OrderCreatedResponse(
        o.getId(),
        o.getProductId(),
        o.getAmountCents(),
        o.getPayee(),
        MoneyUtil.centsToYuanString(o.getAmountCents()),
        o.getExpiresAt());
  }
}
