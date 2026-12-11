package com.nyxos.identity.infrastructure;
import com.nyxos.identity.domain.TokenIssuer;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.nyxos.identity.domain.IdentityExceptions.InvalidTokenException;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class JwtTokenProvider implements TokenIssuer {
  private final RSAKey rsaKey;
  private final String issuer;
  private final long accessTokenTtlSeconds;

  public record TokenPrincipal(UUID userId, String email, List<String> roles) {}

  public JwtTokenProvider(
      @Value("${nyxos.jwt.issuer:https://auth.nyxos.local}") String issuer,
      @Value("${nyxos.jwt.access-token-ttl-seconds:900}") long accessTokenTtlSeconds) {
    this.issuer = issuer;
    this.accessTokenTtlSeconds = accessTokenTtlSeconds;
    try {
      this.rsaKey = new RSAKeyGenerator(2048)
          .keyID("nyxos-rs256-key-1")
          .algorithm(JWSAlgorithm.RS256)
          .keyUse(KeyUse.SIGNATURE)
          .generate();
    } catch (JOSEException e) {
      throw new IllegalStateException("Failed to generate RSA signing key", e);
    }
  }

  public String generateAccessToken(UUID userId, String email, List<String> roles) {
    try {
      Instant now = Instant.now();
      JWTClaimsSet claims = new JWTClaimsSet.Builder()
          .subject(userId.toString())
          .issuer(issuer)
          .issueTime(Date.from(now))
          .expirationTime(Date.from(now.plusSeconds(accessTokenTtlSeconds)))
          .jwtID(UUID.randomUUID().toString())
          .claim("email", email)
          .claim("roles", roles)
          .build();

      SignedJWT signedJWT = new SignedJWT(
          new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(rsaKey.getKeyID()).build(),
          claims);
      signedJWT.sign(new RSASSASigner(rsaKey));
      return signedJWT.serialize();
    } catch (JOSEException e) {
      throw new IllegalStateException("Failed to sign JWT", e);
    }
  }

  public TokenPrincipal validateToken(String token) {
    try {
      SignedJWT signedJWT = SignedJWT.parse(token);
      if (!signedJWT.verify(new RSASSAVerifier(rsaKey.toRSAPublicKey()))) {
        throw new InvalidTokenException("Invalid JWT signature");
      }
      JWTClaimsSet claims = signedJWT.getJWTClaimsSet();
      if (claims.getExpirationTime() == null || claims.getExpirationTime().before(new Date())) {
        throw new InvalidTokenException("JWT token expired");
      }
      UUID userId = UUID.fromString(claims.getSubject());
      String email = claims.getStringClaim("email");
      List<String> roles = claims.getStringListClaim("roles");
      return new TokenPrincipal(userId, email, roles == null ? List.of() : roles);
    } catch (InvalidTokenException e) {
      throw e;
    } catch (Exception e) {
      throw new InvalidTokenException("Malformed or invalid JWT token");
    }
  }

  public Map<String, Object> getJwks() {
    return new JWKSet(rsaKey.toPublicJWK()).toJSONObject();
  }

  public long getAccessTokenTtlSeconds() {
    return accessTokenTtlSeconds;
  }
}