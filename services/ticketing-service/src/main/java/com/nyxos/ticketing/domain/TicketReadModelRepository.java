package com.nyxos.ticketing.domain;

import java.util.List;
import java.util.UUID;

/**
 * CQRS Read Model port (backed by Amazon DynamoDB in AWS).
 */
public interface TicketReadModelRepository {
  record TicketReadView(String ticketId, String orderId, String eventId, String userId, String ticketType, String status, String issuedAt) {}

  void upsert(TicketReadView view);

  void updateStatus(String ticketId, String status);

  List<TicketReadView> findByUserId(UUID userId);
}