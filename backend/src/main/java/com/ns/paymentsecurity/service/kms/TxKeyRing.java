package com.ns.paymentsecurity.service.kms;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public class TxKeyRing {
  public int version = 1;
  public String primary;
  public List<TxKeyRingEntry> keys;

  @JsonIgnoreProperties(ignoreUnknown = true)
  public static class TxKeyRingEntry {
    public String id;
    /** Base64url encoded raw key bytes. */
    public String secretB64Url;
    public long createdAt;
    /** Epoch millis; 0 means never expires (not recommended). */
    public long notAfter;
  }
}

