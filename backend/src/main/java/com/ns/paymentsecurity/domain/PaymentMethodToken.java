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
    name = "payment_method_tokens",
    uniqueConstraints =
        @UniqueConstraint(name = "uq_payment_method_tokens_token", columnNames = {"token"}),
    indexes = {
      @Index(name = "idx_payment_method_tokens_user", columnList = "userId"),
      @Index(name = "idx_payment_method_tokens_account", columnList = "accountId")
    })
public class PaymentMethodToken {

  @Id
  @Column(length = 64)
  private String id;

  @Column(nullable = false, length = 96)
  private String token;

  @Column(nullable = false, length = 64)
  private String userId;

  @Column(nullable = false, length = 64)
  private String accountId;

  @Column(nullable = false, length = 64)
  private String bankCardId;

  @Column(nullable = false, length = 16)
  private String last4;

  @Column(nullable = false, length = 32)
  private String status = "ACTIVE";

  @Column(nullable = false)
  private Instant createdAt = Instant.now();
}

