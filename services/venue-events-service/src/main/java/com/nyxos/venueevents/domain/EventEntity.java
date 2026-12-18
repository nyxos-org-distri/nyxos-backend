package com.nyxos.venueevents.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "event", schema = "venue_events")
public class EventEntity {
  public enum Status { DRAFT, PUBLISHED, CANCELLED }

  @Id
  private UUID id;

  @Column(name = "venue_id", nullable = false)
  private UUID venueId;

  @Column(nullable = false, length = 160)
  private String name;

  @Column(length = 500)
  private String description;

  @Column(name = "starts_at", nullable = false)
  private Instant startsAt;

  @Column(nullable = false)
  private int capacity;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private Status status;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  protected EventEntity() {}

  public EventEntity(UUID id, UUID venueId, String name, String description, Instant startsAt, int capacity) {
    this.id = id != null ? id : UUID.randomUUID();
    this.venueId = venueId;
    this.name = name;
    this.description = description;
    this.startsAt = startsAt;
    this.capacity = capacity;
    this.status = Status.DRAFT;
    this.createdAt = Instant.now();
  }

  public void publish() {
    if (this.status != Status.DRAFT) {
      throw new IllegalStateException("Only DRAFT events can be published. Current status: " + this.status);
    }
    this.status = Status.PUBLISHED;
  }

  public void cancel() {
    if (this.status == Status.CANCELLED) {
      throw new IllegalStateException("Event is already CANCELLED");
    }
    this.status = Status.CANCELLED;
  }

  public UUID getId() { return id; }
  public UUID getVenueId() { return venueId; }
  public String getName() { return name; }
  public String getDescription() { return description; }
  public Instant getStartsAt() { return startsAt; }
  public int getCapacity() { return capacity; }
  public Status getStatus() { return status; }
  public Instant getCreatedAt() { return createdAt; }
}