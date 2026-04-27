package com.ns.paymentsecurity.api.payments;

import com.ns.paymentsecurity.api.payments.dto.InitiatePaymentRequest;
import com.ns.paymentsecurity.api.payments.dto.InitiatePaymentResponse;
import com.ns.paymentsecurity.security.UserPrincipal;
import com.ns.paymentsecurity.service.InitiatedTransactionService;
import com.ns.paymentsecurity.service.PaymentInitiateVerificationService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

  private final PaymentInitiateVerificationService paymentInitiateVerificationService;
  private final InitiatedTransactionService initiatedTransactionService;

  public PaymentController(
      PaymentInitiateVerificationService paymentInitiateVerificationService,
      InitiatedTransactionService initiatedTransactionService) {
    this.paymentInitiateVerificationService = paymentInitiateVerificationService;
    this.initiatedTransactionService = initiatedTransactionService;
  }

  @PostMapping("/initiate")
  public InitiatePaymentResponse initiate(
      Authentication authentication, @Valid @RequestBody InitiatePaymentRequest req) {
    if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal p)) {
      throw new IllegalArgumentException("unauthorized");
    }

    var verified = paymentInitiateVerificationService.verify(p, req);
    initiatedTransactionService.recordIfAbsent(
        verified.orderId(),
        p.userId(),
        verified.amountCents(),
        verified.payee(),
        verified.sensitiveJson());

    return new InitiatePaymentResponse(verified.orderId(), "INITIATED");
  }
}
