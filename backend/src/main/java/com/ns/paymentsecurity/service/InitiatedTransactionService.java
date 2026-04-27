package com.ns.paymentsecurity.service;

import com.ns.paymentsecurity.domain.Transaction;
import com.ns.paymentsecurity.repo.TransactionRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Persists demo {@link Transaction} rows for crypto initiation / audit. Idempotent on {@code orderId}.
 * Sensitive payload is stored only as SHA-256 digest (no PAN at rest).
 */
@Service
public class InitiatedTransactionService {

  private final TransactionRepository txRepo;

  public InitiatedTransactionService(TransactionRepository txRepo) {
    this.txRepo = txRepo;
  }

  @Transactional
  public void recordIfAbsent(
      String orderId, String userId, long amountCents, String payee, String sensitiveJsonUtf8) {
    if (orderId == null || orderId.isBlank() || txRepo.existsById(orderId)) {
      return;
    }
    Transaction tx = new Transaction();
    tx.setOrderId(orderId);
    tx.setUserId(userId);
    tx.setAmountCents(amountCents);
    tx.setPayee(payee);
    tx.setStatus("INITIATED");
    tx.setSensitiveJson(null);
    tx.setSensitivePayloadSha256(sha256Hex(sensitiveJsonUtf8));
    txRepo.save(tx);
  }

  private static String sha256Hex(String s) {
    try {
      MessageDigest md = MessageDigest.getInstance("SHA-256");
      byte[] d = md.digest(s.getBytes(StandardCharsets.UTF_8));
      StringBuilder sb = new StringBuilder(d.length * 2);
      for (byte b : d) {
        sb.append(String.format("%02x", b));
      }
      return sb.toString();
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }
}
