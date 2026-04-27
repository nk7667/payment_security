package com.ns.paymentsecurity.service.kms;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class TxKeyRingBootstrap implements ApplicationRunner {

  private final boolean enabled;
  private final boolean bootstrapIfMissing;
  private final long keyTtlMs;
  private final TxKeyRingProvider provider;
  private final SecureRandom random = new SecureRandom();

  public TxKeyRingBootstrap(
      @Value("${app.tx.keyring.enabled:false}") boolean enabled,
      @Value("${app.tx.keyring.bootstrap-if-missing:false}") boolean bootstrapIfMissing,
      @Value("${app.tx.keyring.key-ttl-ms:86400000}") long keyTtlMs,
      TxKeyRingProvider provider) {
    this.enabled = enabled;
    this.bootstrapIfMissing = bootstrapIfMissing;
    this.keyTtlMs = keyTtlMs;
    this.provider = provider;
  }

  @Override
  public void run(ApplicationArguments args) {
    if (!enabled || !bootstrapIfMissing) {
      return;
    }
    try {
      provider.load();
    } catch (Exception e) {
      // Create initial ring
      long now = System.currentTimeMillis();
      TxKeyRing.TxKeyRingEntry k = new TxKeyRing.TxKeyRingEntry();
      k.id = "k_" + UUID.randomUUID().toString().replace("-", "");
      byte[] raw = new byte[32];
      random.nextBytes(raw);
      k.secretB64Url = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
      k.createdAt = now;
      k.notAfter = now + keyTtlMs;

      TxKeyRing ring = new TxKeyRing();
      ring.version = 1;
      ring.primary = k.id;
      List<TxKeyRing.TxKeyRingEntry> keys = new ArrayList<>();
      keys.add(k);
      ring.keys = keys;
      provider.save(ring);
      log.warn("tx_keyring_bootstrapped: primary={}", k.id);
    }
  }
}

