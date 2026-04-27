package com.ns.paymentsecurity.service;

import com.ns.paymentsecurity.api.auth.dto.TokenResponse;
import com.ns.paymentsecurity.domain.DeviceBinding;
import com.ns.paymentsecurity.domain.RefreshToken;
import com.ns.paymentsecurity.domain.User;
import com.ns.paymentsecurity.repo.DeviceBindingRepository;
import com.ns.paymentsecurity.repo.RefreshTokenRepository;
import com.ns.paymentsecurity.repo.UserRepository;
import io.jsonwebtoken.Claims;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

  private final UserRepository userRepo;
  private final DeviceBindingRepository deviceRepo;
  private final RefreshTokenRepository refreshRepo;
  private final DeviceFingerprintService deviceFingerprintService;
  private final JwtService jwtService;
  private final TxHmacService txHmacService;
  private final BCryptPasswordEncoder passwordEncoder;

  public AuthService(
      UserRepository userRepo,
      DeviceBindingRepository deviceRepo,
      RefreshTokenRepository refreshRepo,
      DeviceFingerprintService deviceFingerprintService,
      JwtService jwtService,
      TxHmacService txHmacService) {
    this.userRepo = userRepo;
    this.deviceRepo = deviceRepo;
    this.refreshRepo = refreshRepo;
    this.deviceFingerprintService = deviceFingerprintService;
    this.jwtService = jwtService;
    this.txHmacService = txHmacService;
    this.passwordEncoder = new BCryptPasswordEncoder(12);
  }

  @Transactional
  public TokenResponse register(String username, String password, String deviceInfo) {
    if (userRepo.existsByUsername(username)) {
      throw new IllegalArgumentException("username_taken");
    }

    User u = new User();
    u.setUsername(username);
    u.setPasswordHash(passwordEncoder.encode(password));
    userRepo.save(u);

    String dfp = deviceFingerprintService.fingerprint(deviceInfo);
    bindDeviceIfNeeded(u.getId(), dfp);

    return issueTokens(u, dfp);
  }

  @Transactional
  public TokenResponse login(String username, String password, String deviceInfo) {
    User u = userRepo.findByUsername(username).orElseThrow(() -> new IllegalArgumentException("bad_credentials"));
    if (!passwordEncoder.matches(password, u.getPasswordHash())) {
      throw new IllegalArgumentException("bad_credentials");
    }

    String dfp = deviceFingerprintService.fingerprint(deviceInfo);
    bindDeviceIfNeeded(u.getId(), dfp);

    return issueTokens(u, dfp);
  }

  @Transactional
  public TokenResponse refresh(String refreshTokenJwt, String deviceInfo) {
    Claims c = jwtService.parseAndVerify(refreshTokenJwt);
    if (!"refresh".equals(c.get("typ", String.class))) {
      throw new IllegalArgumentException("invalid_token_type");
    }

    String userId = c.getSubject();
    String username = c.get("u", String.class);
    String tokenDfp = c.get("dfp", String.class);

    String reqDfp = deviceFingerprintService.fingerprint(deviceInfo);
    if (!reqDfp.equals(tokenDfp)) {
      throw new IllegalArgumentException("device_mismatch");
    }

    String jti = c.getId();
    RefreshToken rt = refreshRepo.findByJti(jti).orElseThrow(() -> new IllegalArgumentException("refresh_revoked"));
    if (rt.isRevoked() || rt.getExpiresAt().isBefore(Instant.now())) {
      throw new IllegalArgumentException("refresh_revoked");
    }

    // rotate refresh token (revoke old, issue new)
    rt.setRevokedAt(Instant.now());
    refreshRepo.save(rt);

    User u = userRepo.findById(userId).orElseThrow(() -> new IllegalArgumentException("user_not_found"));
    // username claim could be stale; use DB username
    u.setUsername(u.getUsername());

    return issueTokens(u, reqDfp);
  }

  @Transactional
  public void logout(String refreshTokenJwt) {
    Claims c = jwtService.parseAndVerify(refreshTokenJwt);
    if (!"refresh".equals(c.get("typ", String.class))) {
      throw new IllegalArgumentException("invalid_token_type");
    }
    String jti = c.getId();
    RefreshToken rt = refreshRepo.findByJti(jti).orElseThrow(() -> new IllegalArgumentException("refresh_revoked"));
    if (!rt.isRevoked()) {
      rt.setRevokedAt(Instant.now());
      refreshRepo.save(rt);
    }
  }

  private void bindDeviceIfNeeded(String userId, String dfp) {
    deviceRepo.findByUserIdAndFingerprintAndActiveTrue(userId, dfp)
        .orElseGet(() -> {
          DeviceBinding b = new DeviceBinding();
          b.setUserId(userId);
          b.setFingerprint(dfp);
          return deviceRepo.save(b);
        });
  }

  private TokenResponse issueTokens(User u, String dfp) {
    String access = jwtService.mintAccessToken(u.getId(), u.getUsername(), dfp);

    String refreshJti = UUID.randomUUID().toString();
    String refresh = jwtService.mintRefreshToken(u.getId(), u.getUsername(), dfp, refreshJti);

    RefreshToken rt = new RefreshToken();
    rt.setUserId(u.getId());
    rt.setJti(refreshJti);
    rt.setDeviceFingerprint(dfp);
    rt.setExpiresAt(Instant.now().plusSeconds(jwtService.getRefreshTtlSeconds()));
    refreshRepo.save(rt);

    String txKeyB64Url =
        Base64.getUrlEncoder()
            .withoutPadding()
            .encodeToString(txHmacService.deriveSessionKey(refreshJti));
    return new TokenResponse(
        access, refresh, jwtService.getAccessTtlSeconds(), jwtService.getRefreshTtlSeconds(), refreshJti, txKeyB64Url);
  }
}

