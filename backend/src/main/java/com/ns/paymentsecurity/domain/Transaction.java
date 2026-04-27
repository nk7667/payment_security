package com.ns.paymentsecurity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
    name = "transactions",
    indexes = {
      @Index(name = "idx_transactions_user", columnList = "userId"),
      @Index(name = "idx_transactions_created", columnList = "createdAt")
    })
public class Transaction {

  @Id
  @Column(length = 64)
  private String orderId;

  @Column(nullable = false, length = 64)
  private String userId;

  @Column(nullable = false)
  private long amountCents;

  @Column(nullable = false, length = 128)
  private String payee;

  @Column(nullable = false, length = 32)
  private String status;

  @Column(nullable = false)
  private Instant createdAt = Instant.now();

  /** @deprecated Demo legacy; new writes use {@link #sensitivePayloadSha256} only. */
  @Column(length = 4000)
  private String sensitiveJson;

  /** SHA-256 hex of UTF-8 sensitive JSON payload (audit without storing PAN). */
  @Column(length = 64)
  private String sensitivePayloadSha256;
}

