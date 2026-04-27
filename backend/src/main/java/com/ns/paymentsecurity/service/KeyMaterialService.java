package com.ns.paymentsecurity.service;

import java.io.InputStream;
import java.security.Key;
import java.security.KeyPair;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.cert.Certificate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

@Service
public class KeyMaterialService {

  private final String kid;
  private final KeyPair rsaKeyPair;

  public KeyMaterialService(
      @Value("${app.keys.kid}") String kid,
      @Value("${server.ssl.key-store}") Resource keyStoreResource,
      @Value("${server.ssl.key-store-password}") String keyStorePassword,
      @Value("${server.ssl.key-store-type}") String keyStoreType,
      @Value("${server.ssl.key-alias}") String alias) {
    this.kid = kid;
    this.rsaKeyPair = loadKeyPair(keyStoreResource, keyStorePassword, keyStoreType, alias);
  }

  public String getKid() {
    return kid;
  }

  public KeyPair getRsaKeyPair() {
    return rsaKeyPair;
  }

  private KeyPair loadKeyPair(Resource res, String password, String type, String alias) {
    try (InputStream is = res.getInputStream()) {
      KeyStore ks = KeyStore.getInstance(type);
      ks.load(is, password.toCharArray());
      Key key = ks.getKey(alias, password.toCharArray());
      if (!(key instanceof PrivateKey priv)) {
        throw new IllegalStateException("keystore_missing_private_key");
      }
      Certificate cert = ks.getCertificate(alias);
      PublicKey pub = cert.getPublicKey();
      return new KeyPair(pub, priv);
    } catch (Exception e) {
      throw new IllegalStateException("keystore_load_failed", e);
    }
  }
}

