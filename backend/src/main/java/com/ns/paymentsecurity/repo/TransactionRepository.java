package com.ns.paymentsecurity.repo;

import com.ns.paymentsecurity.domain.Transaction;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransactionRepository extends JpaRepository<Transaction, String> {}

