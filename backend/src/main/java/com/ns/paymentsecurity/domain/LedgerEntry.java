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
    name = "ledger_entries",
    indexes = {
      @Index(name = "idx_ledger_account", columnList = "accountId"),
      @Index(name = "idx_ledger_transfer", columnList = "transferId"),
      @Index(name = "idx_ledger_created", columnList = "createdAt")
    })
public class LedgerEntry {

  @Id
  @Column(length = 64)
  private String id;

  @Column(nullable = false, length = 64)
  private String transferId;

  @Column(nullable = false, length = 64)
  private String accountId;

  @Column(nullable = false)
  private long amountCents; // signed: debit negative, credit positive

  @Column(nullable = false)
  private Instant createdAt = Instant.now();
}

