package com.ns.paymentsecurity.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;

@Component
public class SecretsValidator implements ApplicationRunner {

  private final boolean requireSecrets;
  private final String deviceHmacKey;
  private final String txHmacMasterKey;
  private final String txHmacMasterKeys;
  private final boolean txKeyRingEnabled;
  private final String txKeyRingPath;
  private final String keystorePassword;

  public SecretsValidator(
      @Value("${app.require-secrets:false}") boolean requireSecrets,
      @Value("${app.device.hmac-key:}") String deviceHmacKey,
      @Value("${app.tx.hmac-master-key:}") String txHmacMasterKey,
      @Value("${app.tx.hmac-master-keys:}") String txHmacMasterKeys,
      @Value("${app.tx.keyring.enabled:false}") boolean txKeyRingEnabled,
      @Value("${app.tx.keyring.path:}") String txKeyRingPath,
      @Value("${server.ssl.key-store-password:}") String keystorePassword) {
    this.requireSecrets = requireSecrets;
    this.deviceHmacKey = deviceHmacKey;
    this.txHmacMasterKey = txHmacMasterKey;
    this.txHmacMasterKeys = txHmacMasterKeys;
    this.txKeyRingEnabled = txKeyRingEnabled;
    this.txKeyRingPath = txKeyRingPath;
    this.keystorePassword = keystorePassword;
  }

  @Override
  public void run(ApplicationArguments args) {
    if (!requireSecrets) {
      return;
    }
    assertStrongSecret("app.device.hmac-key", deviceHmacKey);
    if (txKeyRingEnabled) {
      assertExistingFile("app.tx.keyring.path", txKeyRingPath);
    } else {
      if (txHmacMasterKeys != null && !txHmacMasterKeys.isBlank()) {
        assertStrongSecretList("app.tx.hmac-master-keys", txHmacMasterKeys);
      } else {
        assertStrongSecret("app.tx.hmac-master-key", txHmacMasterKey);
      }
    }
    assertStrongSecret("server.ssl.key-store-password", keystorePassword);
  }

  private static void assertStrongSecret(String name, String v) {
    if (v == null || v.isBlank()) {
      throw new IllegalStateException("missing_secret:" + name);
    }
    String s = v.trim();
    if (s.startsWith("dev-") || s.equalsIgnoreCase("changeit") || s.length() < 16) {
      throw new IllegalStateException("weak_secret:" + name);
    }
  }

  private static void assertStrongSecretList(String name, String csv) {
    if (csv == null || csv.isBlank()) {
      throw new IllegalStateException("missing_secret:" + name);
    }
    String[] parts = csv.split(",");
    int count = 0;
    for (String p : parts) {
      String v = p == null ? "" : p.trim();
      if (v.isBlank()) {
        continue;
      }
      count++;
      assertStrongSecret(name, v);
    }
    if (count == 0) {
      throw new IllegalStateException("missing_secret:" + name);
    }
  }

  private static void assertExistingFile(String name, String path) {
    if (path == null || path.isBlank()) {
      throw new IllegalStateException("missing_secret:" + name);
    }
    Path p = Path.of(path.trim());
    if (!Files.exists(p)) {
      throw new IllegalStateException("missing_secret:" + name);
    }
  }
}

