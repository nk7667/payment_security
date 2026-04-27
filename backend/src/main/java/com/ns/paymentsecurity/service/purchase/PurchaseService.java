package com.ns.paymentsecurity.service.purchase;

import com.ns.paymentsecurity.domain.Purchase;
import com.ns.paymentsecurity.domain.SystemAccounts;
import com.ns.paymentsecurity.domain.Transfer;
import com.ns.paymentsecurity.repo.AccountRepository;
import com.ns.paymentsecurity.repo.PurchaseRepository;
import com.ns.paymentsecurity.service.ledger.TransferService;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PurchaseService {

  private final AccountRepository accountRepository;
  private final PurchaseRepository purchaseRepository;
  private final TransferService transferService;

  public PurchaseService(
      AccountRepository accountRepository,
      PurchaseRepository purchaseRepository,
      TransferService transferService) {
    this.accountRepository = accountRepository;
    this.purchaseRepository = purchaseRepository;
    this.transferService = transferService;
  }

  @Transactional(readOnly = true)
  public List<Purchase> listForUser(String userId) {
    return purchaseRepository.findByUserIdOrderByCreatedAtDesc(userId);
  }

  @Transactional(readOnly = true)
  public Optional<Purchase> findByIdempotencyKeyForUser(String userId, String idempotencyKey) {
    if (userId == null || userId.isBlank()) {
      return Optional.empty();
    }
    if (idempotencyKey == null || idempotencyKey.isBlank()) {
      return Optional.empty();
    }
    return purchaseRepository.findByIdempotencyKeyAndUserId(idempotencyKey, userId);
  }

  public static void assertIdempotentRequestMatches(
      Purchase existing, String accountId, String payee, String productId, long amountCents) {
    if (existing == null) {
      throw new IllegalArgumentException("idempotency_key_mismatch");
    }
    String reqPayee = payee != null ? payee.trim() : "";
    String reqProductId = productId != null && !productId.isBlank() ? productId.trim() : null;
    if (accountId == null || accountId.isBlank()) {
      throw new IllegalArgumentException("idempotency_key_mismatch");
    }
    if (!accountId.equals(existing.getAccountId())) {
      throw new IllegalArgumentException("idempotency_key_mismatch");
    }
    if (amountCents != existing.getAmountCents()) {
      throw new IllegalArgumentException("idempotency_key_mismatch");
    }
    if (!reqPayee.equals(existing.getPayee())) {
      throw new IllegalArgumentException("idempotency_key_mismatch");
    }
    if (reqProductId == null) {
      if (existing.getProductId() != null) {
        throw new IllegalArgumentException("idempotency_key_mismatch");
      }
    } else if (!reqProductId.equals(existing.getProductId())) {
      throw new IllegalArgumentException("idempotency_key_mismatch");
    }
  }

  @Transactional
  public Purchase purchase(
      String userId,
      String accountId,
      String payee,
      String productId,
      long amountCents,
      String idempotencyKey) {
    if (payee == null || payee.isBlank()) {
      throw new IllegalArgumentException("payee_required");
    }
    if (idempotencyKey == null || idempotencyKey.isBlank()) {
      throw new IllegalArgumentException("idempotency_key_required");
    }
    if (amountCents < 0) {
      throw new IllegalArgumentException("amount_invalid");
    }

    var existing = purchaseRepository.findByIdempotencyKey(idempotencyKey);
    if (existing.isPresent()) {
      // 幂等键必须绑定到同一 user；否则会泄露他人的 purchaseId/transferId
      if (!userId.equals(existing.get().getUserId())) {
        throw new IllegalArgumentException("idempotency_key_conflict");
      }
      assertIdempotentRequestMatches(existing.get(), accountId, payee, productId, amountCents);
      return existing.get();
    }

    accountRepository
        .findByIdAndOwnerUserId(accountId, userId)
        .orElseThrow(() -> new IllegalArgumentException("account_forbidden"));

    Purchase p = new Purchase();
    p.setId(UUID.randomUUID().toString());
    p.setUserId(userId);
    p.setAccountId(accountId);
    p.setPayee(payee.trim());
    p.setProductId(productId != null && !productId.isBlank() ? productId.trim() : null);
    p.setAmountCents(amountCents);
    p.setIdempotencyKey(idempotencyKey);
    p.setStatus("PENDING");

    try {
      p = purchaseRepository.save(p);
    } catch (DataIntegrityViolationException e) {
      return purchaseRepository
          .findByIdempotencyKey(idempotencyKey)
          .orElseThrow(() -> new IllegalStateException("idempotency_race"));
    }

    try {
      Transfer t =
          transferService.transfer(
              accountId,
              SystemAccounts.MERCHANT_POOL_ACCOUNT_ID,
              amountCents,
              idempotencyKey);
      p.setTransferId(t.getId());
      p.setStatus("COMPLETED".equals(t.getStatus()) ? "COMPLETED" : t.getStatus());
      return purchaseRepository.save(p);
    } catch (RuntimeException e) {
      p.setStatus("FAILED");
      purchaseRepository.save(p);
      throw e;
    }
  }
}

