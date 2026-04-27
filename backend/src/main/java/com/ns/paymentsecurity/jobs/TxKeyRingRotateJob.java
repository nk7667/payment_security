package com.ns.paymentsecurity.jobs;

import com.ns.paymentsecurity.service.kms.TxKeyRing;
import com.ns.paymentsecurity.service.kms.TxKeyRingProvider;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class TxKeyRingRotateJob {

  private final boolean enabled;
  private final boolean rotateEnabled;
  private final long rotateBeforeMs;
  private final long keyTtlMs;
  private final int maxKeys;
  private final TxKeyRingProvider provider;
  private final SecureRandom random = new SecureRandom();

  public TxKeyRingRotateJob(
      @Value("${app.tx.keyring.enabled:false}") boolean enabled,
      @Value("${app.tx.keyring.rotate-enabled:false}") boolean rotateEnabled,
      @Value("${app.tx.keyring.rotate-before-ms:3600000}") long rotateBeforeMs,
      @Value("${app.tx.keyring.key-ttl-ms:86400000}") long keyTtlMs,
      @Value("${app.tx.keyring.max-keys:3}") int maxKeys,
      TxKeyRingProvider provider) {
    this.enabled = enabled;
    this.rotateEnabled = rotateEnabled;
    this.rotateBeforeMs = rotateBeforeMs;
    this.keyTtlMs = keyTtlMs;
    this.maxKeys = Math.max(2, maxKeys);
    this.provider = provider;
  }

  @Scheduled(fixedDelayString = "${app.tx.keyring.rotate-check-ms:30000}")
  public void rotateIfNeeded() {
    if (!enabled || !rotateEnabled) {
      return;
    }
    try {
      TxKeyRing ring = provider.load();
      long now = System.currentTimeMillis();
      TxKeyRing.TxKeyRingEntry primary = findPrimary(ring);
      boolean needRotate =
          primary == null
              || primary.notAfter == 0L
              || primary.notAfter - now <= rotateBeforeMs;
      if (!needRotate) {
        return;
      }

      TxKeyRing.TxKeyRingEntry newPrimary = new TxKeyRing.TxKeyRingEntry();
      newPrimary.id = "k_" + UUID.randomUUID().toString().replace("-", "");
      byte[] raw = new byte[32];
      random.nextBytes(raw);
      newPrimary.secretB64Url = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
      newPrimary.createdAt = now;
      newPrimary.notAfter = now + keyTtlMs;

      TxKeyRing updated = new TxKeyRing();
      updated.version = ring.version;
      updated.primary = newPrimary.id;
      updated.keys = new ArrayList<>();
      updated.keys.add(newPrimary);
      if (ring.keys != null) {
        updated.keys.addAll(ring.keys);
      }

      // Purge expired and keep maxKeys newest by notAfter/createdAt.
      List<TxKeyRing.TxKeyRingEntry> active = new ArrayList<>();
      for (TxKeyRing.TxKeyRingEntry e : updated.keys) {
        if (e == null || e.id == null || e.id.isBlank() || e.secretB64Url == null || e.secretB64Url.isBlank()) {
          continue;
        }
        if (e.notAfter != 0L && e.notAfter <= now) {
          continue;
        }
        active.add(e);
      }
      active.sort(
          Comparator.comparingLong((TxKeyRing.TxKeyRingEntry e) -> e.notAfter == 0L ? Long.MAX_VALUE : e.notAfter)
              .reversed()
              .thenComparingLong(e -> e.createdAt));
      if (active.size() > maxKeys) {
        active = active.subList(0, maxKeys);
      }
      updated.keys = active;

      provider.save(updated);
      log.warn("tx_keyring_rotated: newPrimary={}", newPrimary.id);
    } catch (Exception e) {
      log.error("tx_keyring_rotate_failed: {}", e.getMessage());
    }
  }

  private static TxKeyRing.TxKeyRingEntry findPrimary(TxKeyRing ring) {
    if (ring == null || ring.primary == null || ring.primary.isBlank() || ring.keys == null) {
      return null;
    }
    String pid = ring.primary.trim();
    for (TxKeyRing.TxKeyRingEntry e : ring.keys) {
      if (e != null && e.id != null && e.id.trim().equals(pid)) {
        return e;
      }
    }
    return null;
  }
}

