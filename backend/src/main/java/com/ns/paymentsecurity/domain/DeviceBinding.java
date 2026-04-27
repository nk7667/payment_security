package com.ns.paymentsecurity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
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
    name = "device_bindings",
    indexes = {
      @Index(name = "idx_device_bindings_user", columnList = "userId"),
      @Index(name = "idx_device_bindings_fingerprint", columnList = "fingerprint")
    })
public class DeviceBinding {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private String id;

  @Column(nullable = false, length = 64)
  private String userId;

  @Column(nullable = false, length = 128)
  private String fingerprint;

  @Column(nullable = false)
  private Instant boundAt = Instant.now();

  @Column(nullable = false)
  private boolean active = true;
}

