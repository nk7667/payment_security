package com.ns.paymentsecurity.service;

import java.nio.charset.StandardCharsets;

public final class MessageDigestUtil {
  private MessageDigestUtil() {}

  public static boolean constantTimeEquals(String a, String b) {
    if (a == null || b == null) return false;
    byte[] aa = a.getBytes(StandardCharsets.UTF_8);
    byte[] bb = b.getBytes(StandardCharsets.UTF_8);
    if (aa.length != bb.length) return false;
    int r = 0;
    for (int i = 0; i < aa.length; i++) {
      r |= aa[i] ^ bb[i];
    }
    return r == 0;
  }
}

