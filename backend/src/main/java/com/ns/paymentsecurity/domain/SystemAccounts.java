package com.ns.paymentsecurity.domain;

public final class SystemAccounts {

  private SystemAccounts() {}

  /** Synthetic owner id for platform / clearing accounts (no login user). */
  public static final String SYSTEM_OWNER_ID = "__system__";

  /** Credits from user purchases aggregate here (double-entry credit leg). */
  public static final String MERCHANT_POOL_ACCOUNT_ID = "merchant-pool";

  public static boolean isMerchantPool(String accountId) {
    return MERCHANT_POOL_ACCOUNT_ID.equals(accountId);
  }
}
