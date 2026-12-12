package com.nyxos.venueevents;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nyxos.venueevents.application.VenueEventsService;
import com.nyxos.venueevents.domain.EventEntity;
import com.nyxos.venueevents.domain.OutboxEvent;
import com.nyxos.venueevents.domain.Venue;
import com.nyxos.venueevents.infrastructure.EventRepository;
import com.nyxos.venueevents.infrastructure.OutboxEventRepository;
import com.nyxos.venueevents.infrastructure.VenueRepository;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class VenueEventsServiceTest {

  @Mock private VenueRepository venueRepository;
  @Mock private EventRepository eventRepository;
  @Mock private OutboxEventRepository outboxRepository;

  private VenueEventsService service;

  @BeforeEach
  void setUp() {
    service = new VenueEventsService(venueRepository, eventRepository, outboxRepository, new ObjectMapper());
  }

  @Test
  void shouldRejectEventExceedingVenueCapacity() {
    UUID venueId = UUID.randomUUID();
    when(venueRepository.findById(venueId)).thenReturn(Optional.of(new Venue(venueId, "Club", "Main St", "Quito", 100)));

    assertThrows(IllegalArgumentException.class,
        () -> service.createDraftEvent(venueId, "Big Party", "Desc", Instant.now(), 150));
  }

  @Test
  void shouldPublishDraftEventAndWriteOutbox() {
    UUID eventId = UUID.randomUUID();
    EventEntity draft = new EventEntity(eventId, UUID.randomUUID(), "Techno Night", "Live DJ", Instant.now(), 80);
    when(eventRepository.findById(eventId)).thenReturn(Optional.of(draft));
    when(eventRepository.save(any())).thenAnswer(i -> i.getArgument(0));

    EventEntity published = service.publishEvent(eventId);

    assertEquals(EventEntity.Status.PUBLISHED, published.getStatus());
    verify(outboxRepository, times(1)).save(any(OutboxEvent.class));
  }

  @Test
  void shouldRejectPublishingAlreadyPublishedEvent() {
    UUID eventId = UUID.randomUUID();
    EventEntity event = new EventEntity(eventId, UUID.randomUUID(), "Night", "Desc", Instant.now(), 80);
    event.publish();
    when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));

    assertThrows(IllegalStateException.class, () -> service.publishEvent(eventId));
  }
}