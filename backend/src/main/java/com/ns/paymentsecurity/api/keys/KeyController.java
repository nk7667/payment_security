package com.ns.paymentsecurity.api.keys;

import com.ns.paymentsecurity.service.JwtService;
import com.ns.paymentsecurity.service.KeyMaterialService;
import java.security.PublicKey;
import java.util.Base64;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/keys")
public class KeyController {

  private final JwtService jwtService;
  private final KeyMaterialService keyMaterialService;

  public KeyController(JwtService jwtService, KeyMaterialService keyMaterialService) {
    this.jwtService = jwtService;
    this.keyMaterialService = keyMaterialService;
  }

  @GetMapping("/rsa-public")
  public Map<String, Object> rsaPublic() {
    PublicKey pk = jwtService.getPublicKey();
    String b64 = Base64.getEncoder().encodeToString(pk.getEncoded());
    return Map.of(
        "kty", "RSA",
        "kid", keyMaterialService.getKid(),
        "format", "x509-der-base64",
        "publicKey", b64);
  }
}

