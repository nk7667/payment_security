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
    name = "accounts",
    indexes = {
      @Index(name = "idx_accounts_owner", columnList = "ownerUserId"),
      @Index(name = "idx_accounts_created", columnList = "createdAt")
    })
public class Account {

  @Id
  @Column(length = 64)
  private String id;

  @Column(nullable = false, length = 64)
  private String ownerUserId;

  @Column(nullable = false, length = 128)
  private String name;

  @Column(nullable = false)
  private long balanceCents;

  @Column(nullable = false)
  private Instant createdAt = Instant.now();
}

