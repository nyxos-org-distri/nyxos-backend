package com.nyxos.ticketing.infrastructure;
import com.nyxos.ticketing.domain.QrCodeSigner;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class QrTokenSigner implements QrCodeSigner {
  private final byte[] secretBytes;

  public QrTokenSigner(@Value("${nyxos.qr.hmac-secret:nyxos-qa-qr-signing-secret-32bytes-minimum!}") String secret) {
    this.secretBytes = secret.getBytes(StandardCharsets.UTF_8);
  }

  public String signQrToken(UUID ticketId, String eventId, UUID userId) {
    try {
      Instant now = Instant.now();
      JWTClaimsSet claims = new JWTClaimsSet.Builder()
          .subject(ticketId.toString())
          .claim("eventId", eventId)
          .claim("userId", userId.toString())
          .issueTime(Date.from(now))
          .expirationTime(Date.from(now.plus(7, ChronoUnit.DAYS)))
          .build();
      SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
      jwt.sign(new MACSigner(secretBytes));
      return jwt.serialize();
    } catch (Exception e) {
      throw new IllegalStateException("Failed to sign QR token", e);
    }
  }

  public String sha256(String token) {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
    } catch (Exception e) {
      throw new IllegalStateException("SHA-256 unavailable", e);
    }
  }
}