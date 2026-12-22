package com.nyxos.accesscontrol.domain;

import java.time.Instant;

public record TicketReplica(
    String ticketId,
    String eventId,
    String userId,
    String ticketType,
    String status,
    Instant usedAt,
    String usedGateId,
    String buyerName,
    String buyerEmail,
    String buyerPhone) {

  public TicketReplica(
      String ticketId,
      String eventId,
      String userId,
      String ticketType,
      String status,
      Instant usedAt,
      String usedGateId) {
    this(ticketId, eventId, userId, ticketType, status, usedAt, usedGateId, null, null, null);
  }

  public TicketReplica markUsed(String gateId) {
    return new TicketReplica(
        ticketId, eventId, userId, ticketType, "USED", Instant.now(), gateId,
        buyerName, buyerEmail, buyerPhone);
  }

  public TicketReplica markCancelled() {
    return new TicketReplica(
        ticketId, eventId, userId, ticketType, "CANCELLED", usedAt, usedGateId,
        buyerName, buyerEmail, buyerPhone);
  }
}