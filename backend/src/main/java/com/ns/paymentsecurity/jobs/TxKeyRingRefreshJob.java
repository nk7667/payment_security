package com.ns.paymentsecurity.jobs;

import com.ns.paymentsecurity.service.TxHmacService;
import com.ns.paymentsecurity.service.kms.TxKeyRing;
import com.ns.paymentsecurity.service.kms.TxKeyRingCodec;
import com.ns.paymentsecurity.service.kms.TxKeyRingProvider;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class TxKeyRingRefreshJob {

  private final boolean enabled;
  private final TxKeyRingProvider provider;
  private final TxHmacService txHmacService;

  public TxKeyRingRefreshJob(
      @Value("${app.tx.keyring.enabled:false}") boolean enabled,
      TxKeyRingProvider provider,
      TxHmacService txHmacService) {
    this.enabled = enabled;
    this.provider = provider;
    this.txHmacService = txHmacService;
  }

  @Scheduled(fixedDelayString = "${app.tx.keyring.refresh-ms:10000}")
  public void refresh() {
    if (!enabled) {
      return;
    }
    try {
      TxKeyRing ring = provider.load();
      byte[][] keys = TxKeyRingCodec.toMasterKeys(ring, System.currentTimeMillis());
      txHmacService.updateMasterKeys(keys);
    } catch (Exception e) {
      // Keep last good keys; just log and retry next cycle.
      log.error("tx_keyring_refresh_failed: {}", e.getMessage());
    }
  }
}

