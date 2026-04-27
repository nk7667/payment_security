package com.ns.paymentsecurity.service;

import com.ns.paymentsecurity.api.payments.dto.InitiatePaymentRequest;
import com.ns.paymentsecurity.domain.RefreshToken;
import com.ns.paymentsecurity.repo.RefreshTokenRepository;
import com.ns.paymentsecurity.security.UserPrincipal;
import com.ns.paymentsecurity.service.security.NonceService;
import java.time.Instant;
import org.springframework.stereotype.Service;

/**
 * Validates anti-replay, signing context (kid), HMAC over canonical params, and decrypts sensitive
 * fields. Pure security boundary — no persistence.
 */
@Service
public class PaymentInitiateVerificationService {

  private final RefreshTokenRepository refreshRepo;
  private final NonceService nonceService;
  private final CanonicalizationService canonicalizationService;
  private final TxHmacService txHmacService;
  private final PaymentCryptoService paymentCryptoService;

  public PaymentInitiateVerificationService(
      RefreshTokenRepository refreshRepo,
      NonceService nonceService,
      CanonicalizationService canonicalizationService,
      TxHmacService txHmacService,
      PaymentCryptoService paymentCryptoService) {
    this.refreshRepo = refreshRepo;
    this.nonceService = nonceService;
    this.canonicalizationService = canonicalizationService;
    this.txHmacService = txHmacService;
    this.paymentCryptoService = paymentCryptoService;
  }

  public VerifiedSecurePayment verify(UserPrincipal p, InitiatePaymentRequest req) {
    nonceService.validateAndStore(p.userId(), req.timestamp(), req.nonce());

    RefreshToken rt =
        refreshRepo.findByJti(req.kid()).orElseThrow(() -> new IllegalArgumentException("kid_invalid"));
    if (rt.isRevoked() || rt.getExpiresAt().isBefore(Instant.now())) {
      throw new IllegalArgumentException("kid_revoked");
    }
    if (!rt.getUserId().equals(p.userId())) {
      throw new IllegalArgumentException("kid_user_mismatch");
    }
    if (!rt.getDeviceFingerprint().equals(p.deviceFingerprint())) {
      throw new IllegalArgumentException("kid_device_mismatch");
    }

    String orderId = req.orderId();
    String canonical =
        canonicalizationService.canonicalTxParams(
            canonicalizationService.txParams(
                orderId,
                p.userId(),
                req.amountCents(),
                req.payee(),
                req.timestamp(),
                req.nonce(),
                req.kid()));

    if (!txHmacService.verify(req.kid(), canonical, req.signature())) {
      throw new IllegalArgumentException("signature_invalid");
    }

    byte[] aesKey = paymentCryptoService.decryptSessionKeyRsaOaepSha256(req.encryptedFields().encryptedKeyB64());
    String aad = req.encryptedFields().aad();
    if (aad == null || aad.isBlank()) {
      aad = "orderId=" + orderId + "&userId=" + p.userId() + "&timestamp=" + req.timestamp();
    }
    String sensitiveJson =
        paymentCryptoService.decryptAesGcmUtf8(
            aesKey, req.encryptedFields().ivB64(), req.encryptedFields().ciphertextB64(), aad);

    return new VerifiedSecurePayment(orderId, req.amountCents(), req.payee(), sensitiveJson);
  }
}
