package com.ns.paymentsecurity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(
    name = "products",
    indexes = {@Index(name = "idx_products_display_order", columnList = "displayOrder")})
public class Product {

  @Id
  @Column(length = 64)
  private String id;

  @Column(nullable = false, length = 256)
  private String label;

  @Column(nullable = false)
  private long amountCents;

  @Column(nullable = false, length = 128)
  private String payee;

  @Column(nullable = false)
  private int displayOrder;
}
