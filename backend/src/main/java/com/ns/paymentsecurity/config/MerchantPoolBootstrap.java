package com.ns.paymentsecurity.config;

import com.ns.paymentsecurity.domain.Account;
import com.ns.paymentsecurity.domain.SystemAccounts;
import com.ns.paymentsecurity.repo.AccountRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(0)
public class MerchantPoolBootstrap implements ApplicationRunner {

  private final AccountRepository accountRepository;

  public MerchantPoolBootstrap(AccountRepository accountRepository) {
    this.accountRepository = accountRepository;
  }

  @Override
  public void run(ApplicationArguments args) {
    if (accountRepository.existsById(SystemAccounts.MERCHANT_POOL_ACCOUNT_ID)) {
      return;
    }
    Account pool = new Account();
    pool.setId(SystemAccounts.MERCHANT_POOL_ACCOUNT_ID);
    pool.setOwnerUserId(SystemAccounts.SYSTEM_OWNER_ID);
    pool.setName("Merchant clearing (pool)");
    pool.setBalanceCents(0L);
    accountRepository.save(pool);
  }
}
