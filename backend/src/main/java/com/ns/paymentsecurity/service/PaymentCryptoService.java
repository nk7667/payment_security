package com.ns.paymentsecurity.service;

import java.nio.charset.StandardCharsets;
import java.security.PrivateKey;
import java.security.spec.MGF1ParameterSpec;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.OAEPParameterSpec;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PSource;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class PaymentCryptoService {

  private static final Logger log = LoggerFactory.getLogger(PaymentCryptoService.class);

  private final JwtService jwtService;

  public PaymentCryptoService(JwtService jwtService) {
    this.jwtService = jwtService;
  }

  public byte[] decryptSessionKeyRsaOaepSha256(String encryptedKeyB64) {
    try {
      // Accept either Base64URL (common in frontend) or standard Base64 (tools/tests).
      byte[] enc = decodeBase64Flexible(encryptedKeyB64);
      PrivateKey sk = jwtService.getPrivateKey();
      // Be explicit about OAEP params (hash + MGF1 hash) for cross-runtime compatibility (Node/WebCrypto/etc.)
      OAEPParameterSpec oaep =
          new OAEPParameterSpec(
              "SHA-256",
              "MGF1",
              MGF1ParameterSpec.SHA256,
              PSource.PSpecified.DEFAULT);
      Cipher cipher = Cipher.getInstance("RSA/ECB/OAEPPadding");
      cipher.init(Cipher.DECRYPT_MODE, sk, oaep);
      return cipher.doFinal(enc);
    } catch (Exception e) {
      log.warn("RSA-OAEP unwrap failed: {}", e.toString());
      throw new IllegalArgumentException("key_unwrap_failed");
    }
  }

  public String decryptAesGcmUtf8(
      byte[] aesKey,
      String ivB64,
      String ciphertextB64,
      String aadUtf8) {
    try {
      byte[] iv = decodeBase64Flexible(ivB64);
      byte[] ciphertext = decodeBase64Flexible(ciphertextB64);
      SecretKey key = new SecretKeySpec(aesKey, "AES");

      Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
      cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, iv));
      if (aadUtf8 != null && !aadUtf8.isEmpty()) {
        cipher.updateAAD(aadUtf8.getBytes(StandardCharsets.UTF_8));
      }
      byte[] pt = cipher.doFinal(ciphertext);
      return new String(pt, StandardCharsets.UTF_8);
    } catch (Exception e) {
      log.warn("AES-GCM decrypt failed: {}", e.toString());
      throw new IllegalArgumentException("aes_gcm_decrypt_failed");
    }
  }

  /**
   * Decode either RFC 4648 Base64URL or standard Base64 (optional padding).
   *
   * <p>Why flexible: frontend uses Base64URL; other clients/tools may use standard Base64.
   */
  private static byte[] decodeBase64Flexible(String s) {
    if (s == null || s.isEmpty()) {
      throw new IllegalArgumentException("empty_b64");
    }
    String padded = s;
    int rem = s.length() % 4;
    if (rem != 0) padded = s + "====".substring(0, 4 - rem);

    // Heuristic: if it contains '-' or '_', it's Base64URL.
    try {
      if (padded.indexOf('-') >= 0 || padded.indexOf('_') >= 0) {
        return Base64.getUrlDecoder().decode(padded);
      }
      // Otherwise try standard first, then URL (some inputs may still be URL-safe but without '-' '_').
      try {
        return Base64.getDecoder().decode(padded);
      } catch (IllegalArgumentException ignored) {
        return Base64.getUrlDecoder().decode(padded);
      }
    } catch (IllegalArgumentException e) {
      throw new IllegalArgumentException("invalid_b64");
    }
  }
}

