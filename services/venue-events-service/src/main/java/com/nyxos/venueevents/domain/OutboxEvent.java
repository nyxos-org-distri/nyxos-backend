package com.nyxos.venueevents.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "outbox_event", schema = "venue_events")
public class OutboxEvent {
  @Id
  private UUID id;

  @Column(nullable = false, length = 120)
  private String topic;

  @Column(name = "aggregate_key", nullable = false, length = 120)
  private String aggregateKey;

  @Column(nullable = false, columnDefinition = "TEXT")
  private String payload;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @Column(name = "published_at")
  private Instant publishedAt;

  protected OutboxEvent() {}

  public OutboxEvent(String topic, String aggregateKey, String payload) {
    this.id = UUID.randomUUID();
    this.topic = topic;
    this.aggregateKey = aggregateKey;
    this.payload = payload;
    this.createdAt = Instant.now();
  }

  public void markPublished() { this.publishedAt = Instant.now(); }

  public UUID getId() { return id; }
  public String getTopic() { return topic; }
  public String getAggregateKey() { return aggregateKey; }
  public String getPayload() { return payload; }
  public Instant getCreatedAt() { return createdAt; }
  public Instant getPublishedAt() { return publishedAt; }
}