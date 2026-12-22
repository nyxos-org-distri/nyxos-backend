package com.nyxos.accesscontrol;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nyxos.accesscontrol.application.AccessControlService;
import com.nyxos.accesscontrol.domain.AccessEventPublisher;
import com.nyxos.accesscontrol.domain.ScanDecision;
import com.nyxos.accesscontrol.domain.TicketReplica;
import com.nyxos.accesscontrol.domain.TicketReplicaStore;
import com.nyxos.accesscontrol.infrastructure.TicketReplicaListener;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class TicketBuyerEnrichmentTest {

  @Test
  void onTicketIssued_replicatesBuyerDetailsAndReturnsThemOnScan() {
    TicketReplicaStore store = mock(TicketReplicaStore.class);
    AccessEventPublisher publisher = mock(AccessEventPublisher.class);
    ObjectMapper mapper = new ObjectMapper();

    TicketReplicaListener listener = new TicketReplicaListener(store, mapper);
    String kafkaPayload = """
        {
          "ticketId": "tkt-vip-100",
          "eventId": "nyxos-opening-night",
          "userId": "user-1",
          "ticketType": "VIP",
          "buyerName": "Davinson Diaz",
          "buyerEmail": "davinson@nyxos.io",
          "buyerPhone": "+593991234567"
        }
        """;

    listener.onTicketIssued(kafkaPayload);

    ArgumentCaptor<TicketReplica> captor = ArgumentCaptor.forClass(TicketReplica.class);
    verify(store).upsert(captor.capture());
    TicketReplica replicated = captor.getValue();
    assertEquals("Davinson Diaz", replicated.buyerName());
    assertEquals("davinson@nyxos.io", replicated.buyerEmail());
    assertEquals("+593991234567", replicated.buyerPhone());
    assertEquals("VIP", replicated.ticketType());

    when(store.findByTicketId("tkt-vip-100")).thenReturn(Optional.of(replicated));
    AccessControlService service = new AccessControlService(store, publisher, mapper);
    ScanDecision decision = service.scan("tkt-vip-100", "", "VIP-GATE-01");

    assertEquals("GRANTED", decision.decision());
    assertEquals("VIP", decision.ticketType());
    assertEquals("Davinson Diaz", decision.buyerName());
    assertEquals("davinson@nyxos.io", decision.buyerEmail());
    assertEquals("+593991234567", decision.buyerPhone());
  }
}