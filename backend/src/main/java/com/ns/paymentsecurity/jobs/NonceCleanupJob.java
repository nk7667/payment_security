package com.ns.paymentsecurity.jobs;

import com.ns.paymentsecurity.repo.NonceRecordRepository;
import java.time.Instant;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class NonceCleanupJob {

  private final NonceRecordRepository nonceRecordRepository;

  public NonceCleanupJob(NonceRecordRepository nonceRecordRepository) {
    this.nonceRecordRepository = nonceRecordRepository;
  }

  /** 定时清理过期 nonce，避免每次验签都写 delete，降低 SQLite 写锁竞争。 */
  @Scheduled(fixedDelay = 60_000L)
  @Transactional
  public void cleanupExpired() {
    nonceRecordRepository.deleteExpiredBefore(Instant.now());
  }
}

