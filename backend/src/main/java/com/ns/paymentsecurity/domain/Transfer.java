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
    name = "transfers",
    indexes = {
      @Index(name = "idx_transfers_from", columnList = "fromAccountId"),
      @Index(name = "idx_transfers_to", columnList = "toAccountId"),
      @Index(name = "idx_transfers_created", columnList = "createdAt")
    })
public class Transfer {

  @Id
  @Column(length = 64)
  private String id;

  @Column(nullable = false, length = 64, unique = true)
  private String idempotencyKey;

  @Column(nullable = false, length = 64)
  private String fromAccountId;

  @Column(nullable = false, length = 64)
  private String toAccountId;

  @Column(nullable = false)
  private long amountCents;

  @Column(nullable = false, length = 32)
  private String status; // PENDING/COMPLETED/FAILED

  @Column(nullable = false)
  private Instant createdAt = Instant.now();
}

