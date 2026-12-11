package com.nyxos.identity.domain;

import java.util.List;
import java.util.UUID;

/**
 * Domain port for issuing access tokens (SOLID: Dependency Inversion + Interface Segregation).
 * Keeps AuthService decoupled from concrete JWT/JWKS cryptographic details.
 */
public interface TokenIssuer {
  String generateAccessToken(UUID userId, String email, List<String> roles);
  long getAccessTokenTtlSeconds();
}
