package com.ns.paymentsecurity.repo;

import com.ns.paymentsecurity.domain.Purchase;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PurchaseRepository extends JpaRepository<Purchase, String> {
  Optional<Purchase> findByIdempotencyKey(String idempotencyKey);

  Optional<Purchase> findByIdempotencyKeyAndUserId(String idempotencyKey, String userId);

  Optional<Purchase> findByIdAndUserId(String id, String userId);

  List<Purchase> findByUserIdOrderByCreatedAtDesc(String userId);
}
