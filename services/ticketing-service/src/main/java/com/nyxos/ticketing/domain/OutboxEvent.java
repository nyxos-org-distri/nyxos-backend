package com.nyxos.ticketing.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "outbox", schema = "ticketing")
public class OutboxEvent {
  @Id
  private UUID id;

  @Column(nullable = false)
  private String topic;

  @Column(name = "message_key", nullable = false)
  private String messageKey;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(nullable = false, columnDefinition = "jsonb")
  private String payload;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(nullable = false, columnDefinition = "jsonb")
  private String headers;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @Column(name = "published_at")
  private Instant publishedAt;

  protected OutboxEvent() {}

  public OutboxEvent(String topic, String messageKey, String payload) {
    this.id = UUID.randomUUID();
    this.topic = topic;
    this.messageKey = messageKey;
    this.payload = payload;
    this.headers = "{}";
    this.createdAt = Instant.now();
  }

  public UUID getId() { return id; }
  public String getTopic() { return topic; }
  public String getMessageKey() { return messageKey; }
  public String getPayload() { return payload; }
  public void markPublished() { this.publishedAt = Instant.now(); }
}