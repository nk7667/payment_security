package com.ns.paymentsecurity.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class MoneyUtil {

  private MoneyUtil() {}

  /**
   * Parse yuan string (e.g. "0.00", "100.50") to cents for initial balances. Minimum is 0.00.
   */
  public static long yuanToCentsNonNegative(String yuan) {
    if (yuan == null || yuan.isBlank()) {
      throw new IllegalArgumentException("amount_invalid");
    }
    BigDecimal bd;
    try {
      bd = new BigDecimal(yuan.trim());
    } catch (NumberFormatException e) {
      throw new IllegalArgumentException("amount_invalid");
    }
    if (bd.scale() > 2) {
      throw new IllegalArgumentException("amount_scale_invalid");
    }
    if (bd.compareTo(BigDecimal.ZERO) < 0) {
      throw new IllegalArgumentException("amount_negative");
    }
    if (bd.compareTo(new BigDecimal("999999999999.99")) > 0) {
      throw new IllegalArgumentException("amount_too_large");
    }
    BigDecimal cents = bd.movePointRight(2).setScale(0, RoundingMode.UNNECESSARY);
    try {
      return cents.longValueExact();
    } catch (ArithmeticException e) {
      throw new IllegalArgumentException("amount_invalid");
    }
  }

  /**
   * Parse yuan string to cents for payments / purchases. Minimum is 0.00 (free items allowed).
   */
  public static long yuanToCents(String yuan) {
    return yuanToCentsNonNegative(yuan);
  }

  /** Two-decimal yuan string for API responses (e.g. "12.34"). */
  public static String centsToYuanString(long cents) {
    if (cents < 0) {
      throw new IllegalArgumentException("amount_invalid");
    }
    BigDecimal bd = BigDecimal.valueOf(cents).movePointLeft(2);
    return bd.setScale(2, RoundingMode.UNNECESSARY).toPlainString();
  }
}

