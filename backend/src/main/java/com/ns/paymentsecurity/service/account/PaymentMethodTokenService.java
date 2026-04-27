package com.ns.paymentsecurity.service.account;

import com.ns.paymentsecurity.domain.BankCard;
import com.ns.paymentsecurity.domain.PaymentMethodToken;
import com.ns.paymentsecurity.repo.AccountRepository;
import com.ns.paymentsecurity.repo.BankCardRepository;
import com.ns.paymentsecurity.repo.PaymentMethodTokenRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentMethodTokenService {

  private final PaymentMethodTokenRepository paymentMethodTokenRepository;
  private final BankCardRepository bankCardRepository;
  private final AccountRepository accountRepository;

  public PaymentMethodTokenService(
      PaymentMethodTokenRepository paymentMethodTokenRepository,
      BankCardRepository bankCardRepository,
      AccountRepository accountRepository) {
    this.paymentMethodTokenRepository = paymentMethodTokenRepository;
    this.bankCardRepository = bankCardRepository;
    this.accountRepository = accountRepository;
  }

  @Transactional
  public PaymentMethodToken tokenizeBoundBankCard(
      String accountId, String bankCardId, String ownerUserId) {
    if (accountId == null || accountId.isBlank()) {
      throw new IllegalArgumentException("account_required");
    }
    if (bankCardId == null || bankCardId.isBlank()) {
      throw new IllegalArgumentException("bank_card_required");
    }
    accountRepository
        .findByIdAndOwnerUserId(accountId, ownerUserId)
        .orElseThrow(() -> new IllegalArgumentException("account_forbidden"));
    BankCard c =
        bankCardRepository
            .findByIdAndAccountId(bankCardId, accountId)
            .orElseThrow(() -> new IllegalArgumentException("bank_card_not_found"));

    PaymentMethodToken t = new PaymentMethodToken();
    t.setId(UUID.randomUUID().toString());
    t.setToken("tok_" + UUID.randomUUID().toString().replace("-", ""));
    t.setUserId(ownerUserId);
    t.setAccountId(accountId);
    t.setBankCardId(bankCardId);
    t.setLast4(BankCardService.last4(c.getPan()));
    t.setStatus("ACTIVE");
    return paymentMethodTokenRepository.save(t);
  }

  @Transactional(readOnly = true)
  public PaymentMethodToken requireActiveForUser(String token, String ownerUserId) {
    if (token == null || token.isBlank()) {
      throw new IllegalArgumentException("payment_method_token_required");
    }
    PaymentMethodToken t =
        paymentMethodTokenRepository
            .findByTokenAndStatus(token.trim(), "ACTIVE")
            .orElseThrow(() -> new IllegalArgumentException("payment_method_token_not_found"));
    if (!ownerUserId.equals(t.getUserId())) {
      throw new IllegalArgumentException("payment_method_token_forbidden");
    }
    return t;
  }
}

