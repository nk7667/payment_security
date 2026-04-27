package com.ns.paymentsecurity.repo;

import com.ns.paymentsecurity.domain.Account;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AccountRepository extends JpaRepository<Account, String> {

  List<Account> findByOwnerUserId(String ownerUserId);

  Optional<Account> findByIdAndOwnerUserId(String id, String ownerUserId);

  @Modifying
  @Query(
      "update Account a set a.balanceCents = a.balanceCents - :amount "
          + "where a.id = :accountId and a.balanceCents >= :amount")
  int debitIfSufficient(@Param("accountId") String accountId, @Param("amount") long amount);

  @Modifying
  @Query("update Account a set a.balanceCents = a.balanceCents + :amount where a.id = :accountId")
  int credit(@Param("accountId") String accountId, @Param("amount") long amount);
}

