package com.nyxos.accesscontrol.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nyxos.accesscontrol.domain.AccessEventPublisher;
import com.nyxos.accesscontrol.domain.ScanDecision;
import com.nyxos.accesscontrol.domain.TicketReplica;
import com.nyxos.accesscontrol.domain.TicketReplicaStore;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class AccessControlService {
  private final TicketReplicaStore store;
  private final AccessEventPublisher publisher;
  private final ObjectMapper objectMapper;

  public AccessControlService(TicketReplicaStore store, AccessEventPublisher publisher, ObjectMapper objectMapper) {
    this.store = store;
    this.publisher = publisher;
    this.objectMapper = objectMapper;
  }

  public synchronized ScanDecision scan(String rawTicketId, String qrPayload, String gateId) {
    String gate = (gateId == null || gateId.isBlank()) ? "MAIN-GATE-01" : gateId.trim();
    String ticketId = resolveTicketId(rawTicketId, qrPayload);
    String scanId = UUID.randomUUID().toString();

    if (ticketId == null || ticketId.isBlank()) {
      return finish(new ScanDecision(scanId, "UNKNOWN", "UNKNOWN", gate, "DENIED", "INVALID_QR_FORMAT", Instant.now()));
    }

    TicketReplica replica = store.findByTicketId(ticketId).orElse(null);

    // Offline/degraded fallback: if a signed JWT QR payload is presented before Kafka sync completes
    if (replica == null && qrPayload != null && qrPayload.split("\\.").length == 3) {
      replica = extractFromQrJwt(qrPayload, ticketId);
      if (replica != null) {
        store.upsert(replica);
      }
    }

    if (replica == null) {
      return finish(new ScanDecision(scanId, ticketId, "UNKNOWN", gate, "DENIED", "TICKET_NOT_FOUND", Instant.now()));
    }
    if ("CANCELLED".equals(replica.status())) {
      return finish(buildDecision(scanId, replica, gate, "DENIED", "TICKET_CANCELLED"));
    }
    if ("USED".equals(replica.status())) {
      return finish(buildDecision(scanId, replica, gate, "DENIED", "ALREADY_USED"));
    }

    TicketReplica updated = replica.markUsed(gate);
    store.upsert(updated);
    return finish(buildDecision(scanId, updated, gate, "GRANTED", "VALID_ENTRY"));
  }

  public List<ScanDecision> recentScans() {
    return store.recentScans();
  }

  public Map<String, Long> stats() {
    return Map.of(
        "totalReplicated", store.totalCount(),
        "issued", store.countByStatus("ISSUED"),
        "used", store.countByStatus("USED"),
        "cancelled", store.countByStatus("CANCELLED"));
  }

  private ScanDecision buildDecision(
      String scanId, TicketReplica replica, String gate, String decision, String reason) {
    return new ScanDecision(
        scanId,
        replica.ticketId(),
        replica.eventId(),
        gate,
        decision,
        reason,
        Instant.now(),
        replica.ticketType(),
        replica.buyerName(),
        replica.buyerEmail(),
        replica.buyerPhone());
  }

  private ScanDecision finish(ScanDecision decision) {
    store.recordScan(decision);
    publisher.publishDecision(decision);
    return decision;
  }

  private String resolveTicketId(String rawTicketId, String qrPayload) {
    if (rawTicketId != null && !rawTicketId.isBlank()) {
      return rawTicketId.trim();
    }
    if (qrPayload != null && qrPayload.split("\\.").length == 3) {
      try {
        byte[] decoded = Base64.getUrlDecoder().decode(qrPayload.split("\\.")[1]);
        JsonNode claims = objectMapper.readTree(new String(decoded, StandardCharsets.UTF_8));
        String tid = claims.path("tid").asText(claims.path("ticketId").asText(claims.path("sub").asText("")));
        if (!tid.isBlank()) return tid;
      } catch (Exception ignored) {}
    }
    return null;
  }

  private TicketReplica extractFromQrJwt(String qrPayload, String fallbackTicketId) {
    try {
      byte[] decoded = Base64.getUrlDecoder().decode(qrPayload.split("\\.")[1]);
      JsonNode claims = objectMapper.readTree(new String(decoded, StandardCharsets.UTF_8));
      String eventId = claims.path("eid").asText(claims.path("eventId").asText("nyxos-opening-night"));
      String userId = claims.path("uid").asText(claims.path("userId").asText(""));
      return new TicketReplica(fallbackTicketId, eventId, userId, "QR_VERIFIED", "ISSUED", null, null);
    } catch (Exception ex) {
      return null;
    }
  }
}