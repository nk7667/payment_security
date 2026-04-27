package com.ns.paymentsecurity.repo;

import com.ns.paymentsecurity.domain.NonceRecord;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NonceRecordRepository extends JpaRepository<NonceRecord, String> {

  Optional<NonceRecord> findByUserIdAndNonce(String userId, String nonce);

  @Modifying
  @Query("DELETE FROM NonceRecord n WHERE n.expiresAt < :now")
  int deleteExpiredBefore(@Param("now") Instant now);
}
