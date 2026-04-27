package com.ns.paymentsecurity.api.accounts;

import com.ns.paymentsecurity.api.accounts.dto.AccountCreatedResponse;
import com.ns.paymentsecurity.api.accounts.dto.AccountResponse;
import com.ns.paymentsecurity.api.accounts.dto.BankCardSummaryResponse;
import com.ns.paymentsecurity.api.accounts.dto.CreateAccountRequest;
import com.ns.paymentsecurity.domain.Account;
import com.ns.paymentsecurity.domain.BankCard;
import com.ns.paymentsecurity.domain.SystemAccounts;
import com.ns.paymentsecurity.repo.AccountRepository;
import com.ns.paymentsecurity.security.UserPrincipal;
import com.ns.paymentsecurity.service.MoneyUtil;
import com.ns.paymentsecurity.service.account.BankCardService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/accounts")
public class AccountController {

  private final AccountRepository accountRepository;
  private final BankCardService bankCardService;

  public AccountController(AccountRepository accountRepository, BankCardService bankCardService) {
    this.accountRepository = accountRepository;
    this.bankCardService = bankCardService;
  }

  @PostMapping
  public AccountCreatedResponse create(
      Authentication authentication, @Valid @RequestBody CreateAccountRequest req) {
    if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal p)) {
      throw new IllegalArgumentException("unauthorized");
    }
    long initialCents = MoneyUtil.yuanToCentsNonNegative(req.initialAmount());

    Account a = new Account();
    a.setId(UUID.randomUUID().toString());
    a.setOwnerUserId(p.userId());
    a.setName(req.name());
    a.setBalanceCents(initialCents);
    accountRepository.save(a);

    BankCard first = bankCardService.issueFirstCardForNewAccount(a.getId());
    BankCardSummaryResponse cardSummary =
        new BankCardSummaryResponse(
            first.getId(),
            BankCardService.maskPan(first.getPan()),
            BankCardService.last4(first.getPan()));

    return new AccountCreatedResponse(a.getId(), a.getName(), a.getBalanceCents(), List.of(cardSummary));
  }

  @GetMapping
  public List<AccountResponse> list(Authentication authentication) {
    if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal p)) {
      throw new IllegalArgumentException("unauthorized");
    }
    return accountRepository.findByOwnerUserId(p.userId()).stream()
        .filter(a -> !SystemAccounts.MERCHANT_POOL_ACCOUNT_ID.equals(a.getId()))
        .map(a -> new AccountResponse(a.getId(), a.getName(), a.getBalanceCents()))
        .toList();
  }

  @GetMapping("/{id}")
  public AccountResponse get(Authentication authentication, @PathVariable("id") String id) {
    if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal p)) {
      throw new IllegalArgumentException("unauthorized");
    }
    Account a =
        accountRepository
            .findByIdAndOwnerUserId(id, p.userId())
            .orElseThrow(() -> new IllegalArgumentException("account_not_found"));
    return new AccountResponse(a.getId(), a.getName(), a.getBalanceCents());
  }
}

