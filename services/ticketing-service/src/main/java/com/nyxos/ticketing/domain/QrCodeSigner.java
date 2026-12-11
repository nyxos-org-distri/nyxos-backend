package com.nyxos.ticketing.domain;

import java.util.UUID;

/**
 * Domain port for signing and hashing ticket QR tokens (SOLID: Dependency Inversion).
 * Keeps TicketingService decoupled from concrete HMAC-SHA256 adapter details.
 */
public interface QrCodeSigner {
  String signQrToken(UUID ticketId, String eventId, UUID userId);
  String sha256(String input);
}
