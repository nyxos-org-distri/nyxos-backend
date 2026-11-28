package com.nyxos.ticketing.domain;

import com.nyxos.ticketing.domain.TicketingExceptions.SoldOutException;
import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "ticket_type", schema = "ticketing")
public class TicketType {
  @Id
  private UUID id;

  @Column(name = "event_id", nullable = false)
  private String eventId;

  @Column(nullable = false)
  private String name;

  @Column(name = "price_cents", nullable = false)
  private long priceCents;

  @Column(nullable = false)
  private String currency;

  @Column(name = "quota_total", nullable = false)
  private int quotaTotal;

  @Column(name = "quantity_sold", nullable = false)
  private int quantitySold;

  @Version
  private long version;

  protected TicketType() {}

  public TicketType(UUID id, String eventId, String name, long priceCents, String currency, int quotaTotal) {
    this.id = id;
    this.eventId = eventId;
    this.name = name;
    this.priceCents = priceCents;
    this.currency = currency;
    this.quotaTotal = quotaTotal;
    this.quantitySold = 0;
  }

  public void reserve(int quantity) {
    if (quantity <= 0 || quantitySold + quantity > quotaTotal) {
      throw new SoldOutException("Insufficient ticket quota for " + name);
    }
    this.quantitySold += quantity;
  }

  public void release(int quantity) {
    this.quantitySold = Math.max(0, this.quantitySold - quantity);
  }

  public int available() { return quotaTotal - quantitySold; }
  public UUID getId() { return id; }
  public String getEventId() { return eventId; }
  public String getName() { return name; }
  public long getPriceCents() { return priceCents; }
  public String getCurrency() { return currency; }
  public int getQuotaTotal() { return quotaTotal; }
  public int getQuantitySold() { return quantitySold; }
}