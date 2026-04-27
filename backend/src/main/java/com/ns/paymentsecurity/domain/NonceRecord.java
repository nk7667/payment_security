package com.ns.paymentsecurity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(
    name = "nonce_records",
    uniqueConstraints =
        @UniqueConstraint(name = "uq_nonce_user_nonce", columnNames = {"user_id", "nonce"}),
    indexes = {@Index(name = "idx_nonce_expires", columnList = "expiresAt")})
public class NonceRecord {

  @Id
  @Column(length = 64)
  private String id;

  @Column(name = "user_id", nullable = false, length = 64)
  private String userId;

  @Column(nullable = false, length = 128)
  private String nonce;

  @Column(nullable = false)
  private Instant expiresAt;
}
