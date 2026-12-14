package com.nyxos.accesscontrol.domain;

import java.time.Instant;

public record TicketReplica(
    String ticketId,
    String eventId,
    String userId,
    String ticketType,
    String status,
    Instant usedAt,
    String usedGateId) {

  public TicketReplica markUsed(String gateId) {
    return new TicketReplica(ticketId, eventId, userId, ticketType, "USED", Instant.now(), gateId);
  }

  public TicketReplica markCancelled() {
    return new TicketReplica(ticketId, eventId, userId, ticketType, "CANCELLED", usedAt, usedGateId);
  }
}