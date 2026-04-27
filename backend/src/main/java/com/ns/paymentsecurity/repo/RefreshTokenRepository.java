package com.ns.paymentsecurity.repo;

import com.ns.paymentsecurity.domain.RefreshToken;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, String> {
  Optional<RefreshToken> findByJti(String jti);
  long deleteByExpiresAtBefore(Instant cutoff);
}

