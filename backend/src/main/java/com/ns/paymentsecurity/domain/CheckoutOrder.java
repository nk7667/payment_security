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
    name = "checkout_orders",
    indexes = {
      @Index(name = "idx_checkout_orders_user", columnList = "userId"),
      @Index(name = "idx_checkout_orders_created", columnList = "createdAt")
    })
public class CheckoutOrder {

  @Id
  @Column(length = 64)
  private String id;

  @Column(nullable = false, length = 64)
  private String userId;

  @Column(nullable = false, length = 64)
  private String productId;

  @Column(nullable = false)
  private long amountCents;

  @Column(nullable = false, length = 128)
  private String payee;

  @Column(nullable = false, length = 16)
  private String status;

  @Column(nullable = false)
  private Instant createdAt = Instant.now();

  @Column(nullable = false)
  private Instant expiresAt;

  /** Set when checkout completes to a {@link Purchase} id (PAID). */
  @Column(length = 64)
  private String purchaseId;
}
