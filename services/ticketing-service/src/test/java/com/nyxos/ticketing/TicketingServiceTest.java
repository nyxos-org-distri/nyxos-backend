package com.nyxos.ticketing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nyxos.ticketing.application.TicketingService;
import com.nyxos.ticketing.domain.*;
import com.nyxos.ticketing.domain.TicketingExceptions.SoldOutException;
import com.nyxos.ticketing.infrastructure.*;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TicketingServiceTest {
  @Mock private TicketTypeRepository ticketTypeRepository;
  @Mock private TicketOrderRepository orderRepository;
  @Mock private TicketRepository ticketRepository;
  @Mock private OutboxEventRepository outboxRepository;
  @Mock private TicketReadModelRepository readModelRepository;
  @Mock private PaymentGateway paymentGateway;

  private TicketingService service;

  @BeforeEach
  void setUp() {
    QrTokenSigner qrSigner = new QrTokenSigner("unit-test-qr-signing-secret-32bytes-minimum!");
    service = new TicketingService(
        ticketTypeRepository, orderRepository, ticketRepository,
        outboxRepository, readModelRepository, paymentGateway, qrSigner, new ObjectMapper());
  }

  @Test
  void shouldIssueTicketWriteOutboxAndProjectToDynamoDb() {
    UUID typeId = UUID.randomUUID();
    UUID userId = UUID.randomUUID();
    TicketType vip = new TicketType(typeId, "nyxos-opening-night", "VIP", 7500, "USD", 10);

    when(orderRepository.findByIdempotencyKey("idem-1")).thenReturn(Optional.empty());
    when(ticketTypeRepository.findById(typeId)).thenReturn(Optional.of(vip));
    when(orderRepository.save(any(TicketOrder.class))).thenAnswer(inv -> inv.getArgument(0));
    when(ticketRepository.save(any(Ticket.class))).thenAnswer(inv -> inv.getArgument(0));
    when(paymentGateway.charge(any(), eq(userId), eq(7500L), eq("USD"))).thenReturn(true);

    TicketingService.OrderResponse response = service.createOrder("idem-1", userId, "vip.guest@nyxos.io", typeId, 1);

    assertThat(response.status()).isEqualTo("ISSUED");
    assertThat(response.tickets()).hasSize(1);
    assertThat(response.tickets().getFirst().qrPayload()).contains(".");
    assertThat(vip.available()).isEqualTo(9);

    ArgumentCaptor<OutboxEvent> outboxCaptor = ArgumentCaptor.forClass(OutboxEvent.class);
    verify(outboxRepository).save(outboxCaptor.capture());
    assertThat(outboxCaptor.getValue().getTopic()).isEqualTo(TicketingService.TOPIC_TICKET_ISSUED);
    verify(readModelRepository).upsert(any(TicketReadModelRepository.TicketReadView.class));
  }

  @Test
  void shouldRejectOrderWhenQuotaIsSoldOut() {
    UUID typeId = UUID.randomUUID();
    TicketType soldOut = new TicketType(typeId, "nyxos-opening-night", "VIP", 7500, "USD", 1);
    soldOut.reserve(1);

    when(orderRepository.findByIdempotencyKey("idem-2")).thenReturn(Optional.empty());
    when(ticketTypeRepository.findById(typeId)).thenReturn(Optional.of(soldOut));

    assertThatThrownBy(() -> service.createOrder("idem-2", UUID.randomUUID(), "vip@nyxos.io", typeId, 1))
        .isInstanceOf(SoldOutException.class);
  }
}