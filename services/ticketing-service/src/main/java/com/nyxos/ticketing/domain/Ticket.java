package com.nyxos.ticketing.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ticket", schema = "ticketing")
public class Ticket {
  @Id
  private UUID id;

  @Column(name = "order_id", nullable = false)
  private UUID orderId;

  @Column(name = "event_id", nullable = false)
  private String eventId;

  @Column(name = "user_id", nullable = false)
  private UUID userId;

  @Column(name = "ticket_type_name", nullable = false)
  private String ticketTypeName;

  @Column(name = "qr_token_hash", nullable = false, unique = true)
  private String qrTokenHash;

  @Column(nullable = false)
  private String status;

  @Column(name = "issued_at", nullable = false)
  private Instant issuedAt;

  @Column(name = "cancelled_at")
  private Instant cancelledAt;

  protected Ticket() {}

  public Ticket(UUID id, UUID orderId, String eventId, UUID userId, String ticketTypeName, String qrTokenHash) {
    this.id = id;
    this.orderId = orderId;
    this.eventId = eventId;
    this.userId = userId;
    this.ticketTypeName = ticketTypeName;
    this.qrTokenHash = qrTokenHash;
    this.status = "ISSUED";
    this.issuedAt = Instant.now();
  }

  public void cancel() {
    this.status = "CANCELLED";
    this.cancelledAt = Instant.now();
  }

  public UUID getId() { return id; }
  public UUID getOrderId() { return orderId; }
  public String getEventId() { return eventId; }
  public UUID getUserId() { return userId; }
  public String getTicketTypeName() { return ticketTypeName; }
  public String getQrTokenHash() { return qrTokenHash; }
  public String getStatus() { return status; }
  public Instant getIssuedAt() { return issuedAt; }
}