package com.nyxos.accesscontrol.infrastructure;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nyxos.accesscontrol.domain.TicketReplica;
import com.nyxos.accesscontrol.domain.TicketReplicaStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class TicketReplicaListener {
  private static final Logger log = LoggerFactory.getLogger(TicketReplicaListener.class);
  private final TicketReplicaStore store;
  private final ObjectMapper objectMapper;

  public TicketReplicaListener(TicketReplicaStore store, ObjectMapper objectMapper) {
    this.store = store;
    this.objectMapper = objectMapper;
  }

  @KafkaListener(topics = "ticketing.ticket-issued.v1", groupId = "access-control-replica")
  public void onTicketIssued(String message) {
    try {
      JsonNode node = objectMapper.readTree(message);
      String ticketId = node.path("ticketId").asText("");
      if (!ticketId.isBlank()) {
        String buyerEmail = textOrFallback(node, "buyerEmail", textOrFallback(node, "email", ""));
        String buyerName = textOrFallback(node, "buyerName", buyerEmail);
        String buyerPhone = textOrFallback(node, "buyerPhone", "");

        store.upsert(new TicketReplica(
            ticketId,
            node.path("eventId").asText("nyxos-opening-night"),
            node.path("userId").asText(""),
            node.path("ticketType").asText("GENERAL"),
            "ISSUED",
            null,
            null,
            buyerName,
            buyerEmail,
            buyerPhone));
        log.info("Replicated issued ticket {} for {} into local door store", ticketId, buyerEmail);
      }
    } catch (Exception ex) {
      log.warn("Failed to process ticket-issued event: {}", ex.getMessage());
    }
  }

  @KafkaListener(topics = "ticketing.ticket-cancelled.v1", groupId = "access-control-replica")
  public void onTicketCancelled(String message) {
    try {
      JsonNode node = objectMapper.readTree(message);
      String ticketId = node.path("ticketId").asText("");
      if (!ticketId.isBlank()) {
        store.findByTicketId(ticketId).ifPresent(existing -> store.upsert(existing.markCancelled()));
        log.info("Marked ticket {} as CANCELLED in local door store", ticketId);
      }
    } catch (Exception ex) {
      log.warn("Failed to process ticket-cancelled event: {}", ex.getMessage());
    }
  }

  private String textOrFallback(JsonNode node, String field, String fallback) {
    JsonNode value = node.path(field);
    return value.isMissingNode() || value.asText().isBlank() ? fallback : value.asText();
  }
}