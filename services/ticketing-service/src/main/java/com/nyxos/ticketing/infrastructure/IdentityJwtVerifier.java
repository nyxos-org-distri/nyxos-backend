package com.nyxos.ticketing.infrastructure;

import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.nyxos.ticketing.domain.TicketingExceptions.UnauthorizedException;
import java.net.URI;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class IdentityJwtVerifier {
  private final String jwksUrl;

  public record AuthenticatedUser(UUID userId, String email, List<String> roles) {}

  public IdentityJwtVerifier(@Value("${nyxos.identity.jwks-url}") String jwksUrl) {
    this.jwksUrl = jwksUrl;
  }

  public AuthenticatedUser verifyBearer(String authHeader) {
    if (authHeader == null || !authHeader.startsWith("Bearer ")) {
      throw new UnauthorizedException("Missing Bearer token");
    }
    try {
      SignedJWT signedJWT = SignedJWT.parse(authHeader.substring(7));
      String kid = signedJWT.getHeader().getKeyID();
      JWKSet jwkSet = JWKSet.load(URI.create(jwksUrl).toURL());
      JWK jwk = kid != null ? jwkSet.getKeyByKeyId(kid) : jwkSet.getKeys().getFirst();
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
}