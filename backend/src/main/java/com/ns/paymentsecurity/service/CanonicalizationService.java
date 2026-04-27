package com.ns.paymentsecurity.service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.stereotype.Service;

@Service
public class CanonicalizationService {

  public String canonicalTxParams(Map<String, String> params) {
    // Sort by ASCII key
    Map<String, String> sorted = new TreeMap<>(params);
    StringBuilder sb = new StringBuilder();
    boolean first = true;
    for (Map.Entry<String, String> e : sorted.entrySet()) {
      if (e.getValue() == null) {
        throw new IllegalArgumentException("canonical_null_value");
      }
      if (!first) sb.append("&");
      first = false;
      sb.append(url(e.getKey())).append("=").append(url(e.getValue()));
    }
    return sb.toString();
  }

  private String url(String s) {
    return URLEncoder.encode(s, StandardCharsets.UTF_8);
  }

  public Map<String, String> txParams(
      String orderId,
      String userId,
      long amountCents,
      String payee,
      long timestamp,
      String nonce,
      String kid) {
    // Preserve intent but sorting is done later.
    Map<String, String> m = new LinkedHashMap<>();
    m.put("amount", String.valueOf(amountCents));
    m.put("kid", kid);
    m.put("nonce", nonce);
    m.put("orderId", orderId);
    m.put("payee", payee);
    m.put("timestamp", String.valueOf(timestamp));
    m.put("userId", userId);
    return m;
  }
}

