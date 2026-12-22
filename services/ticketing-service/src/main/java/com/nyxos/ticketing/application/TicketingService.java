package com.nyxos.ticketing.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nyxos.ticketing.domain.*;
import com.nyxos.ticketing.domain.TicketingExceptions.*;
import com.nyxos.ticketing.infrastructure.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TicketingService {
  public static final String TOPIC_TICKET_ISSUED = "ticketing.ticket-issued.v1";
  public static final String TOPIC_TICKET_CANCELLED = "ticketing.ticket-cancelled.v1";

  private final TicketTypeRepository ticketTypeRepository;
  private final TicketOrderRepository orderRepository;
  private final TicketRepository ticketRepository;
  private final OutboxEventRepository outboxRepository;
  private final TicketReadModelRepository readModelRepository;
  private final PaymentGateway paymentGateway;
  private final QrCodeSigner qrSigner;
  private final ObjectMapper objectMapper;

  public record TicketTypeView(UUID id, String eventId, String name, long priceCents, String currency, int quotaTotal, int available) {}

  public record IssuedTicketView(
      UUID ticketId,
      String eventId,
      String ticketType,
      String status,
      String qrPayload,
      Instant issuedAt,
      String buyerName,
      String buyerEmail,
      String buyerPhone) {
    public IssuedTicketView(
        UUID ticketId, String eventId, String ticketType, String status, String qrPayload, Instant issuedAt) {
      this(ticketId, eventId, ticketType, status, qrPayload, issuedAt, null, null, null);
    }
  }

  public record OrderResponse(UUID orderId, String eventId, String status, int quantity, long totalCents, List<IssuedTicketView> tickets) {}

  public TicketingService(
      TicketTypeRepository ticketTypeRepository,
      TicketOrderRepository orderRepository,
      TicketRepository ticketRepository,
      OutboxEventRepository outboxRepository,
      TicketReadModelRepository readModelRepository,
      PaymentGateway paymentGateway,
      QrCodeSigner qrSigner,
      ObjectMapper objectMapper) {
    this.ticketTypeRepository = ticketTypeRepository;
    this.orderRepository = orderRepository;
    this.ticketRepository = ticketRepository;
    this.outboxRepository = outboxRepository;
    this.readModelRepository = readModelRepository;
    this.paymentGateway = paymentGateway;
    this.qrSigner = qrSigner;
    this.objectMapper = objectMapper;
  }

  @Transactional(readOnly = true)
  public List<TicketTypeView> listTicketTypes(String eventId) {
    return ticketTypeRepository.findByEventId(eventId).stream()
        .map(t -> new TicketTypeView(t.getId(), t.getEventId(), t.getName(), t.getPriceCents(), t.getCurrency(), t.getQuotaTotal(), t.available()))
        .toList();
  }

  @Transactional
  public OrderResponse createOrder(String idempotencyKey, UUID userId, String userEmail, UUID ticketTypeId, int quantity) {
    return createOrder(idempotencyKey, userId, userEmail, null, null, ticketTypeId, quantity);
  }

  /**
   * CQRS Command Side: ACID write to PostgreSQL + Optimistic Locking + Idempotency + Outbox + DynamoDB Projection.
   */
  @Transactional
  public OrderResponse createOrder(
      String idempotencyKey,
      UUID userId,
      String userEmail,
      String buyerName,
      String buyerPhone,
      UUID ticketTypeId,
      int quantity) {
    String effectiveBuyerName = (buyerName != null && !buyerName.isBlank()) ? buyerName.trim() : userEmail;
    String effectiveBuyerPhone = (buyerPhone != null && !buyerPhone.isBlank()) ? buyerPhone.trim() : "";

    TicketOrder existing = orderRepository.findByIdempotencyKey(idempotencyKey).orElse(null);
    if (existing != null) {
      List<IssuedTicketView> existingTickets = ticketRepository.findByOrderId(existing.getId()).stream()
          .map(t -> new IssuedTicketView(
              t.getId(), t.getEventId(), t.getTicketTypeName(), t.getStatus(),
              "REDACTED_ON_REPLAY", t.getIssuedAt(), effectiveBuyerName, userEmail, effectiveBuyerPhone))
          .toList();
      return new OrderResponse(existing.getId(), existing.getEventId(), existing.getStatus(), existing.getQuantity(), existing.getTotalCents(), existingTickets);
    }

    TicketType ticketType = ticketTypeRepository.findById(ticketTypeId)
        .orElseThrow(() -> new ResourceNotFoundException("Ticket type not found: " + ticketTypeId));

    ticketType.reserve(quantity);
    ticketTypeRepository.save(ticketType);

    long totalCents = ticketType.getPriceCents() * quantity;
    TicketOrder order = orderRepository.save(new TicketOrder(
        idempotencyKey, userId, userEmail, ticketType.getEventId(), ticketType.getId(), quantity, totalCents));

    boolean captured = paymentGateway.charge(order.getId(), userId, totalCents, ticketType.getCurrency());
    if (!captured) {
      order.markFailed();
      ticketType.release(quantity);
      orderRepository.save(order);
      ticketTypeRepository.save(ticketType);
      throw new PaymentRejectedException("Payment was rejected for order " + order.getId());
    }

    order.markIssued();
    orderRepository.save(order);

    List<IssuedTicketView> issuedViews = new ArrayList<>();
    for (int i = 0; i < quantity; i++) {
      UUID ticketId = UUID.randomUUID();
      String qrPayload = qrSigner.signQrToken(ticketId, ticketType.getEventId(), userId);
      String qrHash = qrSigner.sha256(qrPayload);

      Ticket ticket = ticketRepository.save(new Ticket(ticketId, order.getId(), ticketType.getEventId(), userId, ticketType.getName(), qrHash));

      Map<String, Object> issuedEvent = new LinkedHashMap<>();
      issuedEvent.put("ticketId", ticketId.toString());
      issuedEvent.put("orderId", order.getId().toString());
      issuedEvent.put("eventId", ticket.getEventId());
      issuedEvent.put("userId", userId.toString());
      issuedEvent.put("email", userEmail);
      issuedEvent.put("buyerEmail", userEmail);
      issuedEvent.put("buyerName", effectiveBuyerName);
      issuedEvent.put("buyerPhone", effectiveBuyerPhone);
      issuedEvent.put("ticketType", ticket.getTicketTypeName());
      issuedEvent.put("qrPayload", qrPayload);
      issuedEvent.put("issuedAt", ticket.getIssuedAt().toString());

      saveOutbox(TOPIC_TICKET_ISSUED, ticketId.toString(), issuedEvent);

      // Project to CQRS Read Model (DynamoDB)
      readModelRepository.upsert(new TicketReadModelRepository.TicketReadView(
          ticketId.toString(),
          order.getId().toString(),
          ticket.getEventId(),
          userId.toString(),
          ticket.getTicketTypeName(),
          ticket.getStatus(),
          ticket.getIssuedAt().toString()
      ));

      issuedViews.add(new IssuedTicketView(
          ticketId,
          ticket.getEventId(),
          ticket.getTicketTypeName(),
          ticket.getStatus(),
          qrPayload,
          ticket.getIssuedAt(),
          effectiveBuyerName,
          userEmail,
          effectiveBuyerPhone));
    }

    return new OrderResponse(order.getId(), order.getEventId(), order.getStatus(), order.getQuantity(), order.getTotalCents(), issuedViews);
  }

  /**
   * CQRS Query Side: Reads directly from Amazon DynamoDB read model (no SQL join/load on write DB).
   */
  public List<TicketReadModelRepository.TicketReadView> getMyTickets(UUID userId) {
    return readModelRepository.findByUserId(userId);
  }

  @Transactional
  public TicketReadModelRepository.TicketReadView cancelTicket(UUID ticketId, UUID requesterId, boolean isAdmin) {
    Ticket ticket = ticketRepository.findById(ticketId)
        .orElseThrow(() -> new ResourceNotFoundException("Ticket not found: " + ticketId));
    if (!isAdmin && !ticket.getUserId().equals(requesterId)) {
      throw new ForbiddenException("Cannot cancel another user's ticket");
    }
    ticket.cancel();
    ticketRepository.save(ticket);

    saveOutbox(TOPIC_TICKET_CANCELLED, ticketId.toString(), Map.of(
        "ticketId", ticketId.toString(),
        "eventId", ticket.getEventId(),
        "userId", ticket.getUserId().toString(),
        "cancelledAt", Instant.now().toString()
    ));

    readModelRepository.updateStatus(ticketId.toString(), "CANCELLED");

    return new TicketReadModelRepository.TicketReadView(
        ticket.getId().toString(),
        ticket.getOrderId().toString(),
        ticket.getEventId(),
        ticket.getUserId().toString(),
        ticket.getTicketTypeName(),
        ticket.getStatus(),
        ticket.getIssuedAt().toString()
    );
  }

  private void saveOutbox(String topic, String key, Map<String, Object> body) {
    try {
      outboxRepository.save(new OutboxEvent(topic, key, objectMapper.writeValueAsString(body)));
    } catch (Exception e) {
      throw new IllegalStateException("Failed to serialize ticketing outbox event", e);
    }
  }
}