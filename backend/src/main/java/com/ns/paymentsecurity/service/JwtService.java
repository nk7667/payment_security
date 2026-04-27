package com.ns.paymentsecurity.service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.KeyPair;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

  private final String issuer;
  private final long accessTtlSeconds;
  private final long refreshTtlSeconds;
  private final KeyPair keyPair;

  public JwtService(
      @Value("${app.jwt.issuer}") String issuer,
      @Value("${app.jwt.access-ttl-seconds}") long accessTtlSeconds,
      @Value("${app.jwt.refresh-ttl-seconds}") long refreshTtlSeconds,
      KeyMaterialService keyMaterialService) {
    this.issuer = issuer;
    this.accessTtlSeconds = accessTtlSeconds;
    this.refreshTtlSeconds = refreshTtlSeconds;
    this.keyPair = keyMaterialService.getRsaKeyPair();
  }

  public long getAccessTtlSeconds() {
    return accessTtlSeconds;
  }

  public long getRefreshTtlSeconds() {
    return refreshTtlSeconds;
  }

  public String mintAccessToken(String userId, String username, String deviceFingerprint) {
    Instant now = Instant.now();
    return Jwts.builder()
        .issuer(issuer)
        .subject(userId)
        .id(UUID.randomUUID().toString())
        .issuedAt(Date.from(now))
        .expiration(Date.from(now.plusSeconds(accessTtlSeconds)))
        .claims(Map.of("u", username, "dfp", deviceFingerprint, "typ", "access"))
        .signWith(keyPair.getPrivate(), SignatureAlgorithm.RS256)
        .compact();
  }

  public String mintRefreshToken(String userId, String username, String deviceFingerprint, String jti) {
    Instant now = Instant.now();
    return Jwts.builder()
        .issuer(issuer)
        .subject(userId)
        .id(jti)
        .issuedAt(Date.from(now))
        .expiration(Date.from(now.plusSeconds(refreshTtlSeconds)))
        .claims(Map.of("u", username, "dfp", deviceFingerprint, "typ", "refresh"))
        .signWith(keyPair.getPrivate(), SignatureAlgorithm.RS256)
        .compact();
  }

  public Claims parseAndVerify(String jwt) {
    return Jwts.parser()
        .verifyWith(keyPair.getPublic())
        .build()
        .parseSignedClaims(jwt)
        .getPayload();
  }

  public PublicKey getPublicKey() {
    return keyPair.getPublic();
  }

  public PrivateKey getPrivateKey() {
    return keyPair.getPrivate();
  }
}

