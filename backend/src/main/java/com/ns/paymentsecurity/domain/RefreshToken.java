package com.ns.paymentsecurity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(
    name = "refresh_tokens",
    indexes = {
      @Index(name = "idx_refresh_tokens_user", columnList = "userId"),
      @Index(name = "idx_refresh_tokens_jti", columnList = "jti")
    })
public class RefreshToken {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private String id;

  @Column(nullable = false, length = 64)
  private String userId;

  @Column(nullable = false, unique = true, length = 64)
  private String jti;

  @Column(nullable = false, length = 128)
  private String deviceFingerprint;

  @Column(nullable = false)
  private Instant expiresAt;

  private Instant revokedAt;

  public boolean isRevoked() {
    return revokedAt != null;
  }
}

