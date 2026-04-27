package com.ns.paymentsecurity.service.account;

import com.ns.paymentsecurity.api.accounts.dto.BankCardSummaryResponse;
import com.ns.paymentsecurity.domain.BankCard;
import com.ns.paymentsecurity.domain.PaymentMethodToken;
import com.ns.paymentsecurity.repo.AccountRepository;
import com.ns.paymentsecurity.repo.BankCardRepository;
import com.ns.paymentsecurity.repo.PaymentMethodTokenRepository;
import java.security.SecureRandom;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BankCardService {

  private static final String BIN = "622202";
  private static final Pattern CARD_NO_IN_JSON = Pattern.compile("\"cardNo\"\\s*:\\s*\"([^\"]*)\"");
  private static final Pattern PM_TOKEN_IN_JSON =
      Pattern.compile("\"paymentMethodToken\"\\s*:\\s*\"([^\"]*)\"");

  private final BankCardRepository bankCardRepository;
  private final AccountRepository accountRepository;
  private final PaymentMethodTokenRepository paymentMethodTokenRepository;
  private final SecureRandom random = new SecureRandom();

  public BankCardService(
      BankCardRepository bankCardRepository,
      AccountRepository accountRepository,
      PaymentMethodTokenRepository paymentMethodTokenRepository) {
    this.bankCardRepository = bankCardRepository;
    this.accountRepository = accountRepository;
    this.paymentMethodTokenRepository = paymentMethodTokenRepository;
  }

  @Transactional
  public BankCard issueForAccount(String accountId, String ownerUserId) {
    accountRepository
        .findByIdAndOwnerUserId(accountId, ownerUserId)
        .orElseThrow(() -> new IllegalArgumentException("account_forbidden"));
    return persistNewCard(accountId);
  }

  @Transactional
  public BankCard issueFirstCardForNewAccount(String accountId) {
    return persistNewCard(accountId);
  }

  private BankCard persistNewCard(String accountId) {
    BankCard c = new BankCard();
    c.setId(UUID.randomUUID().toString());
    c.setAccountId(accountId);
    c.setPan(generatePan());
    return bankCardRepository.save(c);
  }

  private String generatePan() {
    StringBuilder sb = new StringBuilder(BIN);
    for (int i = 0; i < 13; i++) {
      sb.append((char) ('0' + random.nextInt(10)));
    }
    return sb.toString();
  }

  public static String maskPan(String pan) {
    if (pan == null || pan.length() < 4) {
      return "****";
    }
    if (pan.length() <= 8) {
      return "****" + pan.substring(pan.length() - 4);
    }
    return pan.substring(0, 4) + " **** **** " + pan.substring(pan.length() - 4);
  }

  public static String last4(String pan) {
    if (pan == null || pan.length() < 4) {
      return "****";
    }
    return pan.substring(pan.length() - 4);
  }

  @Transactional(readOnly = true)
  public List<BankCardSummaryResponse> listSummaries(String accountId, String ownerUserId) {
    accountRepository
        .findByIdAndOwnerUserId(accountId, ownerUserId)
        .orElseThrow(() -> new IllegalArgumentException("account_forbidden"));
    return bankCardRepository.findByAccountIdOrderByCreatedAtAsc(accountId).stream()
        .map(c -> new BankCardSummaryResponse(c.getId(), maskPan(c.getPan()), last4(c.getPan())))
        .toList();
  }

  @Transactional(readOnly = true)
  public String getPanForOwner(String accountId, String cardId, String ownerUserId) {
    accountRepository
        .findByIdAndOwnerUserId(accountId, ownerUserId)
        .orElseThrow(() -> new IllegalArgumentException("account_forbidden"));
    BankCard c =
        bankCardRepository
            .findByIdAndAccountId(cardId, accountId)
            .orElseThrow(() -> new IllegalArgumentException("bank_card_not_found"));
    return c.getPan();
  }

  /**
   * Ensures decrypted payload {@code {"cardNo":"..."}} matches the bank card bound to this wallet.
   */
  public void assertSensitiveJsonMatchesBoundCard(
      String accountId, String ownerUserId, String bankCardId, String sensitiveJson) {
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

    String token = tryExtractPaymentMethodToken(sensitiveJson);
    if (token != null) {
      PaymentMethodToken t =
          paymentMethodTokenRepository
              .findByTokenAndStatus(token, "ACTIVE")
              .orElseThrow(() -> new IllegalArgumentException("payment_method_token_not_found"));
      if (!ownerUserId.equals(t.getUserId())) {
        throw new IllegalArgumentException("payment_method_token_forbidden");
      }
      if (!accountId.equals(t.getAccountId())) {
        throw new IllegalArgumentException("payment_method_token_mismatch");
      }
      if (!bankCardId.equals(t.getBankCardId())) {
        throw new IllegalArgumentException("payment_method_token_mismatch");
      }
      return;
    }

    // Backward compatible: old payload {"cardNo":"..."} (deprecated)
    String fromPayload = extractCardNo(sensitiveJson);
    if (fromPayload == null || !fromPayload.equals(c.getPan())) {
      throw new IllegalArgumentException("card_mismatch");
    }
  }

  private String extractCardNo(String sensitiveJson) {
    if (sensitiveJson == null || sensitiveJson.isBlank()) {
      return null;
    }
    Matcher m = CARD_NO_IN_JSON.matcher(sensitiveJson);
    if (!m.find()) {
      throw new IllegalArgumentException("sensitive_payload_invalid");
    }
    String v = m.group(1);
    return v != null && !v.isBlank() ? v.trim() : null;
  }

  private String tryExtractPaymentMethodToken(String sensitiveJson) {
    if (sensitiveJson == null || sensitiveJson.isBlank()) {
      return null;
    }
    Matcher m = PM_TOKEN_IN_JSON.matcher(sensitiveJson);
    if (!m.find()) {
      return null;
    }
    String v = m.group(1);
    return v != null && !v.isBlank() ? v.trim() : null;
  }
}

