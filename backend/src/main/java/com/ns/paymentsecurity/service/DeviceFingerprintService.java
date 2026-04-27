package com.ns.paymentsecurity.service;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class DeviceFingerprintService {

  private final byte[] hmacKey;

  public DeviceFingerprintService(
      @Value("${app.device.hmac-key:dev-device-hmac-key-change-me}") String hmacKey) {
    this.hmacKey = hmacKey.getBytes(StandardCharsets.UTF_8);
  }

  public String fingerprint(String deviceInfo) {
    try {
      Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(new SecretKeySpec(hmacKey, "HmacSHA256"));
      byte[] out = mac.doFinal(deviceInfo.getBytes(StandardCharsets.UTF_8));
      return Base64.getUrlEncoder().withoutPadding().encodeToString(out);
    } catch (Exception e) {
      throw new IllegalStateException("fingerprint_failed", e);
    }
  }
}

