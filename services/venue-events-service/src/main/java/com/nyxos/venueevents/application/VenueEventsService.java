package com.nyxos.venueevents.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nyxos.venueevents.domain.EventEntity;
import com.nyxos.venueevents.domain.OutboxEvent;
import com.nyxos.venueevents.domain.Venue;
import com.nyxos.venueevents.infrastructure.EventRepository;
import com.nyxos.venueevents.infrastructure.OutboxEventRepository;
import com.nyxos.venueevents.infrastructure.VenueRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VenueEventsService {
  public static final String TOPIC_EVENT_PUBLISHED = "venue.event-published.v1";
  public static final String TOPIC_EVENT_CANCELLED = "venue.event-cancelled.v1";

  private final VenueRepository venueRepository;
  private final EventRepository eventRepository;
  private final OutboxEventRepository outboxRepository;
  private final ObjectMapper objectMapper;

  public VenueEventsService(
      VenueRepository venueRepository,
      EventRepository eventRepository,
      OutboxEventRepository outboxRepository,
      ObjectMapper objectMapper) {
    this.venueRepository = venueRepository;
    this.eventRepository = eventRepository;
    this.outboxRepository = outboxRepository;
    this.objectMapper = objectMapper;
  }

  @Transactional(readOnly = true)
  public List<Venue> listVenues() {
    return venueRepository.findAll();
  }

  @Transactional
  public Venue createVenue(String name, String address, String city, int maxCapacity) {
    if (maxCapacity <= 0) {
      throw new IllegalArgumentException("Venue maxCapacity must be positive");
    }
    return venueRepository.save(new Venue(UUID.randomUUID(), name, address, city, maxCapacity));
  }

  @Transactional(readOnly = true)
  public List<EventEntity> listEvents(boolean publishedOnly) {
    return publishedOnly ? eventRepository.findByStatus(EventEntity.Status.PUBLISHED) : eventRepository.findAll();
  }

  @Transactional
  public EventEntity createDraftEvent(UUID venueId, String name, String description, Instant startsAt, int capacity) {
    Venue venue = venueRepository.findById(venueId)
        .orElseThrow(() -> new NoSuchElementException("Venue not found: " + venueId));
    if (capacity <= 0 || capacity > venue.getMaxCapacity()) {
      throw new IllegalArgumentException("Event capacity must be between 1 and venue maxCapacity (" + venue.getMaxCapacity() + ")");
    }
    return eventRepository.save(new EventEntity(UUID.randomUUID(), venueId, name, description, startsAt, capacity));
  }

  @Transactional
  public EventEntity publishEvent(UUID eventId) {
    EventEntity event = eventRepository.findById(eventId)
        .orElseThrow(() -> new NoSuchElementException("Event not found: " + eventId));
    event.publish();
    EventEntity saved = eventRepository.save(event);
    saveOutbox(TOPIC_EVENT_PUBLISHED, saved.getId().toString(), Map.of(
        "eventId", saved.getId().toString(),
        "venueId", saved.getVenueId().toString(),
        "name", saved.getName(),
        "startsAt", saved.getStartsAt().toString(),
        "capacity", saved.getCapacity(),
        "status", saved.getStatus().name()
    ));
    return saved;
  }

  @Transactional
  public EventEntity cancelEvent(UUID eventId, String reason) {
    EventEntity event = eventRepository.findById(eventId)
        .orElseThrow(() -> new NoSuchElementException("Event not found: " + eventId));
    event.cancel();
    EventEntity saved = eventRepository.save(event);
    saveOutbox(TOPIC_EVENT_CANCELLED, saved.getId().toString(), Map.of(
        "eventId", saved.getId().toString(),
        "venueId", saved.getVenueId().toString(),
        "reason", reason != null ? reason : "Cancelled by manager",
        "cancelledAt", Instant.now().toString()
    ));
    return saved;
  }

  private void saveOutbox(String topic, String key, Map<String, Object> body) {
    try {
      outboxRepository.save(new OutboxEvent(topic, key, objectMapper.writeValueAsString(body)));
    } catch (Exception e) {
      throw new IllegalStateException("Failed to serialize outbox payload", e);
    }
  }
}