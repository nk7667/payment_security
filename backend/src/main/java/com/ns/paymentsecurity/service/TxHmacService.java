package com.ns.paymentsecurity.service;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicReference;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class TxHmacService {

  private final AtomicReference<byte[][]> masterKeysRef = new AtomicReference<>();

  public TxHmacService(
      @Value("${app.tx.hmac-master-keys:}") String masterKeys,
      @Value("${app.tx.hmac-master-key:}") String legacySingleMasterKey) {
    String raw = (masterKeys != null && !masterKeys.isBlank()) ? masterKeys : legacySingleMasterKey;
    if (raw == null || raw.isBlank()) {
      throw new IllegalStateException("missing_secret:app.tx.hmac-master-keys");
    }
    String[] parts = raw.split(",");
    byte[][] parsed =
        java.util.Arrays.stream(parts)
            .map(String::trim)
            .filter(s -> !s.isBlank())
            .map(s -> s.getBytes(StandardCharsets.UTF_8))
            .toArray(byte[][]::new);
    if (parsed.length == 0) {
      throw new IllegalStateException("missing_secret:app.tx.hmac-master-keys");
    }
    this.masterKeysRef.set(parsed);
  }

  private static byte[] deriveSessionKey(byte[] masterKey, String kid) {
    // Derive per-refresh-token signing key: K_session = HMAC(master, kid)
    try {
      Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(new SecretKeySpec(masterKey, "HmacSHA256"));
      return mac.doFinal(kid.getBytes(StandardCharsets.UTF_8));
    } catch (Exception e) {
      throw new IllegalStateException("derive_key_failed", e);
    }
  }

  /** Derives session signing key using the current primary master key. */
  public byte[] deriveSessionKey(String kid) {
    byte[][] keys = masterKeysRef.get();
    return deriveSessionKey(keys[0], kid);
  }

  public String signBase64Url(String kid, String canonical) {
    try {
      // Use the first key for signing (current primary)
      byte[][] keys = masterKeysRef.get();
      byte[] key = deriveSessionKey(keys[0], kid);
      Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(new SecretKeySpec(key, "HmacSHA256"));
      byte[] sig = mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8));
      return Base64.getUrlEncoder().withoutPadding().encodeToString(sig);
    } catch (Exception e) {
      throw new IllegalStateException("hmac_failed", e);
    }
  }

  public boolean verify(String kid, String canonical, String signatureB64Url) {
    if (signatureB64Url == null) {
      return false;
    }
    byte[][] masterKeys = masterKeysRef.get();
    // Support key rotation: verify against any configured master key.
    for (byte[] mk : masterKeys) {
      String expected = signBase64UrlWithMaster(mk, kid, canonical);
      if (MessageDigestUtil.constantTimeEquals(expected, signatureB64Url)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Hot-reloads master keys. The first key is used for signing; all keys are accepted for verify.
   */
  public void updateMasterKeys(byte[][] newKeys) {
    if (newKeys == null || newKeys.length == 0) {
      throw new IllegalArgumentException("tx_master_keys_required");
    }
    for (byte[] k : newKeys) {
      if (k == null || k.length < 16) {
        throw new IllegalArgumentException("tx_master_key_too_short");
      }
    }
    masterKeysRef.set(newKeys);
  }

  private static String signBase64UrlWithMaster(byte[] masterKey, String kid, String canonical) {
    try {
      byte[] key = deriveSessionKey(masterKey, kid);
      Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(new SecretKeySpec(key, "HmacSHA256"));
      byte[] sig = mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8));
      return Base64.getUrlEncoder().withoutPadding().encodeToString(sig);
    } catch (Exception e) {
      throw new IllegalStateException("hmac_failed", e);
    }
  }
}

