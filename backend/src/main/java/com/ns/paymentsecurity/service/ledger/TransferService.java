package com.ns.paymentsecurity.service.ledger;

import com.ns.paymentsecurity.domain.LedgerEntry;
import com.ns.paymentsecurity.domain.Transfer;
import com.ns.paymentsecurity.repo.AccountRepository;
import com.ns.paymentsecurity.repo.LedgerEntryRepository;
import com.ns.paymentsecurity.repo.TransferRepository;
import java.time.Duration;
import java.util.UUID;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.jpa.JpaSystemException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TransferService {

  private final AccountRepository accountRepository;
  private final TransferRepository transferRepository;
  private final LedgerEntryRepository ledgerEntryRepository;

  public TransferService(
      AccountRepository accountRepository,
      TransferRepository transferRepository,
      LedgerEntryRepository ledgerEntryRepository) {
    this.accountRepository = accountRepository;
    this.transferRepository = transferRepository;
    this.ledgerEntryRepository = ledgerEntryRepository;
  }

  public Transfer transfer(
      String fromAccountId, String toAccountId, long amountCents, String idempotencyKey) {
    // SQLite（尤其 WAL + 多连接）在高频写入下偶发 SQLITE_BUSY(_SNAPSHOT)；做一个轻量重试，避免 e2e 抖动。
    int maxAttempts = 5;
    for (int attempt = 1; attempt <= maxAttempts; attempt++) {
      try {
        return transferTx(fromAccountId, toAccountId, amountCents, idempotencyKey);
      } catch (CannotAcquireLockException | JpaSystemException e) {
        if (!isSqliteBusy(e) || attempt == maxAttempts) {
          throw e;
        }
        sleepQuietly(Duration.ofMillis(40L * attempt));
      }
    }
    throw new IllegalStateException("unreachable");
  }

  @Transactional
  Transfer transferTx(
      String fromAccountId, String toAccountId, long amountCents, String idempotencyKey) {
    if (fromAccountId == null || fromAccountId.isBlank()) {
      throw new IllegalArgumentException("from_account_invalid");
    }
    if (toAccountId == null || toAccountId.isBlank()) {
      throw new IllegalArgumentException("to_account_invalid");
    }
    if (fromAccountId.equals(toAccountId)) {
      throw new IllegalArgumentException("same_account");
    }
    if (amountCents < 0) {
      throw new IllegalArgumentException("amount_invalid");
    }
    if (idempotencyKey == null || idempotencyKey.isBlank()) {
      throw new IllegalArgumentException("idempotency_key_required");
    }

    // Fast path: idempotency hit
    var existing = transferRepository.findByIdempotencyKey(idempotencyKey);
    if (existing.isPresent()) {
      return existing.get();
    }

    // Ensure both accounts exist before we mutate balances
    if (accountRepository.findById(fromAccountId).isEmpty()) {
      throw new IllegalArgumentException("from_account_not_found");
    }
    if (accountRepository.findById(toAccountId).isEmpty()) {
      throw new IllegalArgumentException("to_account_not_found");
    }

    // Insert transfer record first to claim the idempotency key.
    Transfer t = new Transfer();
    t.setId(UUID.randomUUID().toString());
    t.setIdempotencyKey(idempotencyKey);
    t.setFromAccountId(fromAccountId);
    t.setToAccountId(toAccountId);
    t.setAmountCents(amountCents);
    t.setStatus("PENDING");

    try {
      t = transferRepository.save(t);
    } catch (DataIntegrityViolationException e) {
      // Another request with same idempotency key won the race.
      return transferRepository
          .findByIdempotencyKey(idempotencyKey)
          .orElseThrow(() -> new IllegalStateException("idempotency_race"));
    }

    // Atomic debit with sufficient-funds condition.
    int debited = accountRepository.debitIfSufficient(fromAccountId, amountCents);
    if (debited != 1) {
      t.setStatus("FAILED");
      transferRepository.save(t);
      throw new IllegalArgumentException("insufficient_funds");
    }

    int credited = accountRepository.credit(toAccountId, amountCents);
    if (credited != 1) {
      // Compensate debit if credit failed (should not happen if we checked existence).
      accountRepository.credit(fromAccountId, amountCents);
      t.setStatus("FAILED");
      transferRepository.save(t);
      throw new IllegalArgumentException("to_account_not_found");
    }

    if (amountCents > 0) {
      LedgerEntry debit = new LedgerEntry();
      debit.setId(UUID.randomUUID().toString());
      debit.setTransferId(t.getId());
      debit.setAccountId(fromAccountId);
      debit.setAmountCents(-amountCents);

      LedgerEntry credit = new LedgerEntry();
      credit.setId(UUID.randomUUID().toString());
      credit.setTransferId(t.getId());
      credit.setAccountId(toAccountId);
      credit.setAmountCents(amountCents);

      ledgerEntryRepository.save(debit);
      ledgerEntryRepository.save(credit);
    }

    t.setStatus("COMPLETED");
    return transferRepository.save(t);
  }

  private static boolean isSqliteBusy(Throwable e) {
    String m = e.getMessage();
    return m != null && (m.contains("SQLITE_BUSY") || m.contains("database is locked"));
  }

  private static void sleepQuietly(Duration d) {
    try {
      Thread.sleep(d.toMillis());
    } catch (InterruptedException ie) {
      Thread.currentThread().interrupt();
    }
  }
}

