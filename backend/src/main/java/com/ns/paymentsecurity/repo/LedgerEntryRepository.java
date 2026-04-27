package com.ns.paymentsecurity.repo;

import com.ns.paymentsecurity.domain.LedgerEntry;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, String> {
  List<LedgerEntry> findByAccountIdOrderByCreatedAtDesc(String accountId);
}

