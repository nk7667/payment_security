package com.ns.paymentsecurity.repo;

import com.ns.paymentsecurity.domain.PaymentMethodToken;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentMethodTokenRepository extends JpaRepository<PaymentMethodToken, String> {
  Optional<PaymentMethodToken> findByTokenAndStatus(String token, String status);
}

