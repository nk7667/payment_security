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
    name = "bank_cards",
    indexes = {@Index(name = "idx_bank_cards_account", columnList = "accountId")})
public class BankCard {

  @Id
  @Column(length = 64)
  private String id;

  @Column(nullable = false, length = 64)
  private String accountId;

  /** Demo PAN (digits only), never log in production systems. */
  @Column(nullable = false, length = 32)
  private String pan;

  @Column(nullable = false)
  private Instant createdAt = Instant.now();
}
