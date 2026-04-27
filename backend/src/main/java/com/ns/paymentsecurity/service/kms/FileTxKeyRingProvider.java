package com.ns.paymentsecurity.service.kms;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class FileTxKeyRingProvider implements TxKeyRingProvider {

  private final ObjectMapper objectMapper;
  private final Path path;

  public FileTxKeyRingProvider(
      ObjectMapper objectMapper, @Value("${app.tx.keyring.path:./keys/tx-hmac-keyring.json}") String path) {
    this.objectMapper = objectMapper;
    this.path = Path.of(path);
  }

  @Override
  public TxKeyRing load() {
    try {
      if (!Files.exists(path)) {
        throw new IllegalStateException("tx_keyring_not_found");
      }
      return objectMapper.readValue(Files.readAllBytes(path), TxKeyRing.class);
    } catch (IOException e) {
      throw new IllegalStateException("tx_keyring_load_failed", e);
    }
  }

  @Override
  public void save(TxKeyRing ring) {
    try {
      Path parent = path.getParent();
      if (parent != null) {
        Files.createDirectories(parent);
      }
      byte[] bytes = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(ring);
      Path tmp = path.resolveSibling(path.getFileName().toString() + ".tmp");
      Files.write(tmp, bytes);
      Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    } catch (IOException e) {
      throw new IllegalStateException("tx_keyring_save_failed", e);
    }
  }
}

