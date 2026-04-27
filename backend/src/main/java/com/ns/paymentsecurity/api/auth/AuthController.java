package com.ns.paymentsecurity.api.auth;

import com.ns.paymentsecurity.api.auth.dto.LoginRequest;
import com.ns.paymentsecurity.api.auth.dto.LogoutRequest;
import com.ns.paymentsecurity.api.auth.dto.RefreshRequest;
import com.ns.paymentsecurity.api.auth.dto.RegisterRequest;
import com.ns.paymentsecurity.api.auth.dto.TokenResponse;
import com.ns.paymentsecurity.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

  private final AuthService authService;

  public AuthController(AuthService authService) {
    this.authService = authService;
  }

  @PostMapping("/register")
  public TokenResponse register(@Valid @RequestBody RegisterRequest req) {
    return authService.register(req.username(), req.password(), req.deviceInfo());
  }

  @PostMapping("/login")
  public TokenResponse login(@Valid @RequestBody LoginRequest req) {
    return authService.login(req.username(), req.password(), req.deviceInfo());
  }

  @PostMapping("/refresh")
  public TokenResponse refresh(@Valid @RequestBody RefreshRequest req) {
    return authService.refresh(req.refreshToken(), req.deviceInfo());
  }

  @PostMapping("/logout")
  public void logout(@Valid @RequestBody LogoutRequest req) {
    authService.logout(req.refreshToken());
  }
}

