package com.nyxos.occupancy.infrastructure;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nyxos.occupancy.application.OccupancyService;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class KafkaOccupancyConsumer {
  private static final Logger log = LoggerFactory.getLogger(KafkaOccupancyConsumer.class);

  private final OccupancyService occupancyService;
  private final ObjectMapper objectMapper;

  public KafkaOccupancyConsumer(OccupancyService occupancyService, ObjectMapper objectMapper) {
    this.occupancyService = occupancyService;
    this.objectMapper = objectMapper;
  }

  @KafkaListener(topics = "venue.event-published.v1", groupId = "${spring.kafka.consumer.group-id:occupancy-counters}")
  public void onEventPublished(String message) {
    try {
      JsonNode node = objectMapper.readTree(message);
      String eventId = textOrDefault(node, "eventId", "");
      int capacity = node.path("capacity").asInt(500);
      if (!eventId.isBlank()) {
        occupancyService.initializeEvent(eventId, capacity);
      }
    } catch (Exception ex) {
      log.warn("Could not process venue.event-published.v1: {}", ex.getMessage());
    }
  }

  @KafkaListener(topics = "access.entry-registered.v1", groupId = "${spring.kafka.consumer.group-id:occupancy-counters}")
  public void onEntryRegistered(String message) {
    try {
      JsonNode node = objectMapper.readTree(message);
      String eventId = textOrDefault(node, "eventId", "nyxos-opening-night");
      String entryId = textOrDefault(node, "entryId",
          textOrDefault(node, "ticketId", UUID.randomUUID().toString()));
      String zone = textOrDefault(node, "zone", textOrDefault(node, "gateId", "MAIN"));
      occupancyService.registerEntry(eventId, entryId, zone);
    } catch (Exception ex) {
      log.warn("Could not process access.entry-registered.v1: {}", ex.getMessage());
    }
  }

  @KafkaListener(topics = "access.exit-registered.v1", groupId = "${spring.kafka.consumer.group-id:occupancy-counters}")
  public void onExitRegistered(String message) {
    try {
      JsonNode node = objectMapper.readTree(message);
      String eventId = textOrDefault(node, "eventId", "nyxos-opening-night");
      String exitId = textOrDefault(node, "exitId", UUID.randomUUID().toString());
      String zone = textOrDefault(node, "zone", textOrDefault(node, "gateId", "MAIN"));
      occupancyService.registerExit(eventId, exitId, zone);
    } catch (Exception ex) {
      log.warn("Could not process access.exit-registered.v1: {}", ex.getMessage());
    }
  }

  private String textOrDefault(JsonNode node, String field, String fallback) {
    JsonNode value = node.path(field);
    return value.isMissingNode() || value.asText().isBlank() ? fallback : value.asText();
  }
}