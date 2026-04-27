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
    name = "purchases",
    uniqueConstraints = @UniqueConstraint(name = "uq_purchases_idempotency", columnNames = "idempotencyKey"),
    indexes = {
      @Index(name = "idx_purchases_user", columnList = "userId"),
      @Index(name = "idx_purchases_created", columnList = "createdAt")
    })
public class Purchase {

  @Id
  @Column(length = 64)
  private String id;

  @Column(nullable = false, length = 64)
  private String userId;

  @Column(nullable = false, length = 64)
  private String accountId;

  /** Merchant / payee identifier (e.g. merchant-001). */
  @Column(nullable = false, length = 128)
  private String payee;

  @Column(length = 64)
  private String productId;

  @Column(nullable = false)
  private long amountCents;

  @Column(nullable = false, length = 64)
  private String idempotencyKey;

  @Column(nullable = false, length = 32)
  private String status;

  @Column(length = 64)
  private String transferId;

  @Column(nullable = false)
  private Instant createdAt = Instant.now();
}
