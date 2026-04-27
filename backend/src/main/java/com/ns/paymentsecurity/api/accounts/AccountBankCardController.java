package com.ns.paymentsecurity.api.accounts;

import com.ns.paymentsecurity.api.accounts.dto.BankCardPanResponse;
import com.ns.paymentsecurity.api.accounts.dto.BankCardSummaryResponse;
import com.ns.paymentsecurity.domain.BankCard;
import com.ns.paymentsecurity.security.UserPrincipal;
import com.ns.paymentsecurity.service.account.BankCardService;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/accounts/{accountId}/bank-cards")
public class AccountBankCardController {

  private final BankCardService bankCardService;
  private final boolean panApiEnabled;

  public AccountBankCardController(
      BankCardService bankCardService,
      @Value("${app.demo.pan-api-enabled:false}") boolean panApiEnabled) {
    this.bankCardService = bankCardService;
    this.panApiEnabled = panApiEnabled;
  }

  @GetMapping
  public List<BankCardSummaryResponse> list(
      Authentication authentication, @PathVariable("accountId") String accountId) {
    if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal p)) {
      throw new IllegalArgumentException("unauthorized");
    }
    return bankCardService.listSummaries(accountId, p.userId());
  }

  /** Issue another card bound to this wallet (demo). */
  @PostMapping
  public BankCardSummaryResponse issue(
      Authentication authentication, @PathVariable("accountId") String accountId) {
    if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal p)) {
      throw new IllegalArgumentException("unauthorized");
    }
    BankCard c = bankCardService.issueForAccount(accountId, p.userId());
    return new BankCardSummaryResponse(
        c.getId(), BankCardService.maskPan(c.getPan()), BankCardService.last4(c.getPan()));
  }

  /** Returns full PAN for the client to build the encrypted payload (demo only). */
  @GetMapping("/{cardId}/pan")
  public BankCardPanResponse pan(
      Authentication authentication,
      @PathVariable("accountId") String accountId,
      @PathVariable("cardId") String cardId) {
    if (!panApiEnabled) {
      throw new IllegalArgumentException("pan_api_disabled");
    }
    if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal p)) {
      throw new IllegalArgumentException("unauthorized");
    }
    String pan = bankCardService.getPanForOwner(accountId, cardId, p.userId());
    return new BankCardPanResponse(pan);
  }
}
