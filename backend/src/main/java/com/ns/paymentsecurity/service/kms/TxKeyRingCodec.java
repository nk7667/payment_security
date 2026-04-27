package com.ns.paymentsecurity.service.kms;

import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

public final class TxKeyRingCodec {
  private TxKeyRingCodec() {}

  /**
   * Returns master keys ordered with primary first, then other active keys (notAfter==0 or notAfter
   * in future). Keys are raw bytes decoded from base64url.
   */
  public static byte[][] toMasterKeys(TxKeyRing ring, long nowMs) {
    if (ring == null) {
      throw new IllegalArgumentException("tx_keyring_required");
    }
    if (ring.primary == null || ring.primary.isBlank()) {
      throw new IllegalArgumentException("tx_keyring_primary_required");
    }
    if (ring.keys == null || ring.keys.isEmpty()) {
      throw new IllegalArgumentException("tx_keyring_keys_required");
    }

    Map<String, byte[]> activeById = new LinkedHashMap<>();
    for (TxKeyRing.TxKeyRingEntry e : ring.keys) {
      if (e == null || e.id == null || e.id.isBlank() || e.secretB64Url == null || e.secretB64Url.isBlank()) {
        continue;
      }
      boolean active = e.notAfter == 0L || e.notAfter > nowMs;
      if (!active) {
        continue;
      }
      byte[] raw;
      try {
        raw = Base64.getUrlDecoder().decode(e.secretB64Url);
      } catch (IllegalArgumentException iae) {
        throw new IllegalArgumentException("tx_keyring_secret_invalid", iae);
      }
      activeById.put(e.id.trim(), raw);
    }

    byte[] primary = activeById.get(ring.primary.trim());
    if (primary == null) {
      throw new IllegalArgumentException("tx_keyring_primary_missing");
    }

    byte[][] out = new byte[activeById.size()][];
    out[0] = primary;
    int i = 1;
    for (Map.Entry<String, byte[]> kv : activeById.entrySet()) {
      if (kv.getKey().equals(ring.primary.trim())) {
        continue;
      }
      out[i++] = kv.getValue();
    }
    return out;
  }
}

