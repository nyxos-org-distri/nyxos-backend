package com.nyxos.ticketing.infrastructure;

import com.nyxos.ticketing.domain.OutboxEvent;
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

  @Scheduled(fixedDelay = 2000)
  @Transactional
  public void publishPendingEvents() {
    List<OutboxEvent> pending = outboxRepository.findTop50ByPublishedAtIsNullOrderByCreatedAtAsc();
    for (OutboxEvent event : pending) {
      try {
        kafkaTemplate.send(event.getTopic(), event.getMessageKey(), event.getPayload()).get();
        event.markPublished();
        outboxRepository.save(event);
        log.info("Published ticketing outbox event {} to topic {}", event.getId(), event.getTopic());
      } catch (Exception e) {
        log.warn("Failed to publish outbox event {} to {}: {}", event.getId(), event.getTopic(), e.getMessage());
        break;
      }
    }
  }
}