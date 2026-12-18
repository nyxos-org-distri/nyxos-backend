package com.nyxos.venueevents.infrastructure;

import com.nyxos.venueevents.domain.OutboxEvent;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class OutboxPublisher {
  private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);
  private final OutboxEventRepository outboxRepository;
  private final KafkaTemplate<String, String> kafkaTemplate;

  public OutboxPublisher(OutboxEventRepository outboxRepository, KafkaTemplate<String, String> kafkaTemplate) {
    this.outboxRepository = outboxRepository;
    this.kafkaTemplate = kafkaTemplate;
  }

  @Scheduled(fixedDelayString = "${nyxos.outbox.poll-ms:3000}")
  @Transactional
  public void publishPending() {
    List<OutboxEvent> pending = outboxRepository.findTop50ByPublishedAtIsNullOrderByCreatedAtAsc();
    for (OutboxEvent event : pending) {
      try {
        kafkaTemplate.send(event.getTopic(), event.getAggregateKey(), event.getPayload()).get();
        event.markPublished();
        outboxRepository.save(event);
      } catch (Exception ex) {
        log.warn("Failed to publish outbox event {}: {}", event.getId(), ex.getMessage());
      }
    }
  }
}