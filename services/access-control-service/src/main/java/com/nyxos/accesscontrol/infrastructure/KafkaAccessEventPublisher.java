package com.nyxos.accesscontrol.infrastructure;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nyxos.accesscontrol.domain.AccessEventPublisher;
import com.nyxos.accesscontrol.domain.ScanDecision;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class KafkaAccessEventPublisher implements AccessEventPublisher {
  private static final Logger log = LoggerFactory.getLogger(KafkaAccessEventPublisher.class);
  public static final String TOPIC_GRANTED = "access.entry-registered.v1";
  public static final String TOPIC_REJECTED = "access.entry-rejected.v1";

  private final KafkaTemplate<String, String> kafkaTemplate;
  private final ObjectMapper objectMapper;

  public KafkaAccessEventPublisher(KafkaTemplate<String, String> kafkaTemplate, ObjectMapper objectMapper) {
    this.kafkaTemplate = kafkaTemplate;
    this.objectMapper = objectMapper;
  }

  @Override
  public void publishDecision(ScanDecision decision) {
    String topic = "GRANTED".equals(decision.decision()) ? TOPIC_GRANTED : TOPIC_REJECTED;
    try {
      String payload = objectMapper.writeValueAsString(decision);
      kafkaTemplate.send(topic, decision.ticketId() != null ? decision.ticketId() : decision.scanId(), payload);
    } catch (Exception ex) {
      log.warn("Could not publish access event to {}: {}", topic, ex.getMessage());
    }
  }
}