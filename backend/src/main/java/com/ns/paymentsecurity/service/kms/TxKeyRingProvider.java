package com.ns.paymentsecurity.service.kms;

public interface TxKeyRingProvider {
  TxKeyRing load();

  void save(TxKeyRing ring);
}

