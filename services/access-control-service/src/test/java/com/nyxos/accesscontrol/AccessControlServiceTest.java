package com.nyxos.accesscontrol;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nyxos.accesscontrol.application.AccessControlService;
import com.nyxos.accesscontrol.domain.AccessEventPublisher;
import com.nyxos.accesscontrol.domain.ScanDecision;
import com.nyxos.accesscontrol.domain.TicketReplica;
import com.nyxos.accesscontrol.infrastructure.InMemoryTicketReplicaStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AccessControlServiceTest {

  @Mock private AccessEventPublisher publisher;
  private InMemoryTicketReplicaStore store;
  private AccessControlService service;

  @BeforeEach
  void setUp() {
    store = new InMemoryTicketReplicaStore();
    service = new AccessControlService(store, publisher, new ObjectMapper());
  }

  @Test
  void shouldGrantFirstEntryAndDenyDuplicateReEntry() {
    store.upsert(new TicketReplica("tkt-1", "nyxos-opening-night", "user-1", "VIP", "ISSUED", null, null));

    ScanDecision first = service.scan("tkt-1", null, "GATE-VIP");
    ScanDecision second = service.scan("tkt-1", null, "GATE-VIP");

    assertEquals("GRANTED", first.decision());
    assertEquals("VALID_ENTRY", first.reason());
    assertEquals("DENIED", second.decision());
    assertEquals("ALREADY_USED", second.reason());
    verify(publisher, times(2)).publishDecision(any(ScanDecision.class));
  }

  @Test
  void shouldDenyCancelledTicket() {
    store.upsert(new TicketReplica("tkt-2", "nyxos-opening-night", "user-2", "GENERAL", "CANCELLED", null, null));

    ScanDecision decision = service.scan("tkt-2", null, "GATE-MAIN");

    assertEquals("DENIED", decision.decision());
    assertEquals("TICKET_CANCELLED", decision.reason());
  }

  @Test
  void shouldDenyUnknownTicket() {
    ScanDecision decision = service.scan("unknown-999", null, "GATE-MAIN");

    assertEquals("DENIED", decision.decision());
    assertEquals("TICKET_NOT_FOUND", decision.reason());
  }
}