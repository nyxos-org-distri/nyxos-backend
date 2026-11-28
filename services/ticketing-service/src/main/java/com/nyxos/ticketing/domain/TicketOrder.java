package com.nyxos.ticketing.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ticket_order", schema = "ticketing")
public class TicketOrder {
  @Id
  private UUID id;

  @Column(name = "idempotency_key", nullable = false, unique = true)
  private String idempotencyKey;

  @Column(name = "user_id", nullable = false)
  private UUID userId;

  @Column(name = "user_email", nullable = false)
  private String userEmail;

  @Column(name = "event_id", nullable = false)
  private String eventId;

  @Column(name = "ticket_type_id", nullable = false)
  private UUID ticketTypeId;

  @Column(nullable = false)
  private int quantity;

  @Column(name = "total_cents", nullable = false)
  private long totalCents;

  @Column(nullable = false)
  private String status;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  protected TicketOrder() {}

  public TicketOrder(String idempotencyKey, UUID userId, String userEmail, String eventId, UUID ticketTypeId, int quantity, long totalCents) {
    this.id = UUID.randomUUID();
    this.idempotencyKey = idempotencyKey;
    this.userId = userId;
    this.userEmail = userEmail;
    this.eventId = eventId;
    this.ticketTypeId = ticketTypeId;
    this.quantity = quantity;
    this.totalCents = totalCents;
    this.status = "PENDING_PAYMENT";
    this.createdAt = Instant.now();
    this.updatedAt = this.createdAt;
  }

  public void markIssued() { this.status = "ISSUED"; this.updatedAt = Instant.now(); }
  public void markFailed() { this.status = "FAILED"; this.updatedAt = Instant.now(); }

  public UUID getId() { return id; }
  public String getIdempotencyKey() { return idempotencyKey; }
  public UUID getUserId() { return userId; }
  public String getUserEmail() { return userEmail; }
  public String getEventId() { return eventId; }
  public UUID getTicketTypeId() { return ticketTypeId; }
  public int getQuantity() { return quantity; }
  public long getTotalCents() { return totalCents; }
  public String getStatus() { return status; }
  public Instant getCreatedAt() { return createdAt; }
}