package com.nyxos.venueevents.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "venue", schema = "venue_events")
public class Venue {
  @Id
  private UUID id;

  @Column(nullable = false, length = 150)
  private String name;

  @Column(nullable = false, length = 250)
  private String address;

  @Column(nullable = false, length = 80)
  private String city;

  @Column(name = "max_capacity", nullable = false)
  private int maxCapacity;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  protected Venue() {}

  public Venue(UUID id, String name, String address, String city, int maxCapacity) {
    this.id = id != null ? id : UUID.randomUUID();
    this.name = name;
    this.address = address;
    this.city = city;
    this.maxCapacity = maxCapacity;
    this.createdAt = Instant.now();
  }

  public UUID getId() { return id; }
  public String getName() { return name; }
  public String getAddress() { return address; }
  public String getCity() { return city; }
  public int getMaxCapacity() { return maxCapacity; }
  public Instant getCreatedAt() { return createdAt; }
}