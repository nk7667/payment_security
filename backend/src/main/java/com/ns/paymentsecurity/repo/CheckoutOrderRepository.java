package com.ns.paymentsecurity.repo;

import com.ns.paymentsecurity.domain.CheckoutOrder;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CheckoutOrderRepository extends JpaRepository<CheckoutOrder, String> {

  Optional<CheckoutOrder> findByIdAndUserId(String id, String userId);

  List<CheckoutOrder> findByUserIdOrderByCreatedAtDesc(String userId);

  Optional<CheckoutOrder> findByPurchaseId(String purchaseId);
}
