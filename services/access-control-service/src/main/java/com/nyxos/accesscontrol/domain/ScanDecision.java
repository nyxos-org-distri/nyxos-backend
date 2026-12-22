package com.nyxos.accesscontrol.domain;

import java.time.Instant;

public record ScanDecision(
    String scanId,
    String ticketId,
    String eventId,
    String gateId,
    String decision,
    String reason,
    Instant scannedAt,
    String ticketType,
    String buyerName,
    String buyerEmail,
    String buyerPhone) {

  public ScanDecision(
      String scanId,
      String ticketId,
      String eventId,
      String gateId,
      String decision,
      String reason,
      Instant scannedAt) {
    this(scanId, ticketId, eventId, gateId, decision, reason, scannedAt, null, null, null, null);
  }
}