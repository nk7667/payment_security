package com.ns.paymentsecurity.repo;

import com.ns.paymentsecurity.domain.BankCard;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BankCardRepository extends JpaRepository<BankCard, String> {

  List<BankCard> findByAccountIdOrderByCreatedAtAsc(String accountId);

  Optional<BankCard> findByIdAndAccountId(String id, String accountId);
}
