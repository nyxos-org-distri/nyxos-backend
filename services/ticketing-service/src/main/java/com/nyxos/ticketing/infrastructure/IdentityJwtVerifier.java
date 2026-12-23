package com.nyxos.ticketing.infrastructure;

import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.nyxos.ticketing.domain.TicketingExceptions.UnauthorizedException;
import com.nyxos.ticketing.domain.TokenVerifier;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class IdentityJwtVerifier implements TokenVerifier {
  private static final Duration JWKS_CACHE_TTL = Duration.ofMinutes(5);

  private final String jwksUrl;
  private volatile JWKSet cachedJwkSet;
  private volatile Instant cacheExpiresAt = Instant.EPOCH;

  public IdentityJwtVerifier(@Value("${nyxos.identity.jwks-url}") String jwksUrl) {
    this.jwksUrl = jwksUrl;
  }

  @Override
  public AuthenticatedUser verifyBearer(String authHeader) {
    if (authHeader == null || !authHeader.startsWith("Bearer ")) {
      throw new UnauthorizedException("Missing Bearer token");
    }
    try {
      SignedJWT signedJWT = SignedJWT.parse(authHeader.substring(7));
      String kid = signedJWT.getHeader().getKeyID();
      JWK jwk = resolveKey(kid);
      if (!(jwk instanceof RSAKey rsaKey) || !signedJWT.verify(new RSASSAVerifier(rsaKey.toRSAPublicKey()))) {
        throw new UnauthorizedException("Invalid JWT signature");
      }
      JWTClaimsSet claims = signedJWT.getJWTClaimsSet();
      if (claims.getExpirationTime() == null || claims.getExpirationTime().before(new Date())) {
        throw new UnauthorizedException("JWT token expired");
      }
      UUID userId = UUID.fromString(claims.getSubject());
      String email = claims.getStringClaim("email");
      List<String> roles = claims.getStringListClaim("roles");
      return new AuthenticatedUser(userId, email, roles == null ? List.of() : roles);
    } catch (UnauthorizedException e) {
      throw e;
    } catch (Exception e) {
      throw new UnauthorizedException("Token validation failed: " + e.getMessage());
    }
  }

  private JWK resolveKey(String kid) throws Exception {
    JWKSet jwkSet = getOrRefreshJwks(false);
    JWK jwk = findKey(jwkSet, kid);
    if (jwk == null) {
      // Force refresh once in case identity-service rotated its RS256 signing key
      jwkSet = getOrRefreshJwks(true);
      jwk = findKey(jwkSet, kid);
    }
    return jwk;
  }

  private synchronized JWKSet getOrRefreshJwks(boolean forceRefresh) throws Exception {
    if (forceRefresh || cachedJwkSet == null || Instant.now().isAfter(cacheExpiresAt)) {
      cachedJwkSet = JWKSet.load(URI.create(jwksUrl).toURL());
      cacheExpiresAt = Instant.now().plus(JWKS_CACHE_TTL);
    }
    return cachedJwkSet;
  }

  private JWK findKey(JWKSet jwkSet, String kid) {
    if (jwkSet.getKeys().isEmpty()) {
      return null;
    }
    return kid != null ? jwkSet.getKeyByKeyId(kid) : jwkSet.getKeys().getFirst();
  }
}