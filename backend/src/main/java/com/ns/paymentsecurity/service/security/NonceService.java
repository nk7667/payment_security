package com.ns.paymentsecurity.service.security;

import com.ns.paymentsecurity.domain.NonceRecord;
import com.ns.paymentsecurity.repo.NonceRecordRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NonceService {

  private static final Duration ALLOWED_SKEW = Duration.ofMinutes(5);
  private static final Duration NONCE_TTL = Duration.ofMinutes(6);

  private final Clock clock = Clock.systemUTC();
  private final NonceRecordRepository nonceRecordRepository;

  public NonceService(NonceRecordRepository nonceRecordRepository) {
    this.nonceRecordRepository = nonceRecordRepository;
  }

  /** 独立提交，避免外层事务回滚导致 nonce 被重复利用。 */
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void validateAndStore(String userId, long timestampMillis, String nonce) {
    Instant now = Instant.now(clock);
    Instant ts = Instant.ofEpochMilli(timestampMillis);
    Duration skew = Duration.between(ts, now).abs();
    if (skew.compareTo(ALLOWED_SKEW) > 0) {
      throw new IllegalArgumentException("timestamp_out_of_range");
    }

    Instant exp = now.plus(NONCE_TTL);
    NonceRecord r = new NonceRecord();
    r.setId(UUID.randomUUID().toString());
    r.setUserId(userId);
    r.setNonce(nonce);
    r.setExpiresAt(exp);
    try {
      nonceRecordRepository.save(r);
    } catch (DataIntegrityViolationException e) {
      // 唯一约束 (user_id, nonce) 触发：同一 nonce 在有效期内被重复使用（重放/并发重复提交）
      throw new IllegalArgumentException("nonce_replay");
    }
  }
}

