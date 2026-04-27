package com.ns.paymentsecurity.api.paymentmethods;

import com.ns.paymentsecurity.api.paymentmethods.dto.TokenizePaymentMethodRequest;
import com.ns.paymentsecurity.api.paymentmethods.dto.TokenizePaymentMethodResponse;
import com.ns.paymentsecurity.domain.PaymentMethodToken;
import com.ns.paymentsecurity.security.UserPrincipal;
import com.ns.paymentsecurity.service.account.BankCardService;
import com.ns.paymentsecurity.service.account.PaymentMethodTokenService;
import org.springframework.security.core.Authentication;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/api/payment-methods", produces = MediaType.APPLICATION_JSON_VALUE)
public class PaymentMethodController {

  private final PaymentMethodTokenService paymentMethodTokenService;

  public PaymentMethodController(PaymentMethodTokenService paymentMethodTokenService) {
    this.paymentMethodTokenService = paymentMethodTokenService;
  }

  @PostMapping(path = "/tokenize", consumes = MediaType.APPLICATION_JSON_VALUE)
  public TokenizePaymentMethodResponse tokenize(
      Authentication authentication, @RequestBody TokenizePaymentMethodRequest req) {
    if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal p)) {
      throw new IllegalArgumentException("unauthorized");
    }
    PaymentMethodToken t =
        paymentMethodTokenService.tokenizeBoundBankCard(req.accountId(), req.bankCardId(), p.userId());
    String mask = "**** **** **** " + t.getLast4();
    return new TokenizePaymentMethodResponse(t.getToken(), t.getLast4(), mask);
  }
}

