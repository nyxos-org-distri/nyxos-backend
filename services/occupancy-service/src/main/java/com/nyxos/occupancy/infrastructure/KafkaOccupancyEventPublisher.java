package com.nyxos.occupancy.infrastructure;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nyxos.occupancy.domain.OccupancyEventPublisher;
import com.nyxos.occupancy.domain.OccupancySnapshot;
import java.time.Instant;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class KafkaOccupancyEventPublisher implements OccupancyEventPublisher {
  public static final String TOPIC_UPDATED = "occupancy.updated.v1";
  public static final String TOPIC_THRESHOLD = "occupancy.threshold-reached.v1";

  private static final Logger log = LoggerFactory.getLogger(KafkaOccupancyEventPublisher.class);

  private final KafkaTemplate<String, String> kafkaTemplate;
  private final ObjectMapper objectMapper;

  public KafkaOccupancyEventPublisher(
      KafkaTemplate<String, String> kafkaTemplate, ObjectMapper objectMapper) {
    this.kafkaTemplate = kafkaTemplate;
    this.objectMapper = objectMapper;
  }

  @Override
  public void publishUpdated(OccupancySnapshot snapshot) {
    send(TOPIC_UPDATED, snapshot.eventId(), Map.of(
        "eventId", snapshot.eventId(),
        "total", snapshot.currentCount(),
        "maxCapacity", snapshot.maxCapacity(),
        "percentage", snapshot.percentage(),
        "status", snapshot.status(),
        "zones", snapshot.zones(),
        "timestamp", snapshot.updatedAt().toString()));
  }

  @Override
  public void publishThresholdReached(String eventId, int threshold, long currentCount, double percentage) {
    send(TOPIC_THRESHOLD, eventId, Map.of(
        "eventId", eventId,
        "threshold", threshold,
        "total", currentCount,
        "percentage", percentage,
        "timestamp", Instant.now().toString()));
  }

  private void send(String topic, String key, Map<String, Object> payload) {
    try {
      String json = objectMapper.writeValueAsString(payload);
      kafkaTemplate.send(topic, key, json);
    } catch (Exception ex) {
      log.warn("Failed to publish {} for event {}: {}", topic, key, ex.getMessage());
    }
  }
}