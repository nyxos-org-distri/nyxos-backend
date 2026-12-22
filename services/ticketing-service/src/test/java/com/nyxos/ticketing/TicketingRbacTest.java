package com.nyxos.ticketing;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.nyxos.ticketing.api.TicketingController;
import com.nyxos.ticketing.application.TicketingService;
import com.nyxos.ticketing.domain.TokenVerifier;
import com.nyxos.ticketing.domain.TokenVerifier.AuthenticatedUser;
import com.nyxos.ticketing.domain.TokenVerifier.RoleForbiddenException;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TicketingRbacTest {

  @Test
  void createOrder_rejectsUnauthorizedRoleWithForbidden() {
    TicketingService service = mock(TicketingService.class);
    TokenVerifier verifier = authHeader ->
        new AuthenticatedUser(UUID.randomUUID(), "door@nyxos.io", List.of("DOOR_STAFF"));
    TicketingController controller = new TicketingController(service, verifier);

    assertThrows(
        RoleForbiddenException.class,
        () -> controller.createOrder("Bearer fake", "idem-1", new TicketingController.CreateOrderRequest(UUID.randomUUID(), 1)));

    verifyNoInteractions(service);
  }

  @Test
  void createOrder_allowsGuestRole() {
    TicketingService service = mock(TicketingService.class);
    UUID userId = UUID.randomUUID();
    UUID ticketTypeId = UUID.randomUUID();
    TokenVerifier verifier = authHeader ->
        new AuthenticatedUser(userId, "guest@nyxos.io", List.of("GUEST"));
    TicketingController controller = new TicketingController(service, verifier);

    controller.createOrder("Bearer fake", "idem-2", new TicketingController.CreateOrderRequest(ticketTypeId, 2));

    verify(service).createOrder(
    "idem-2",
    userId,
    "guest@nyxos.io",
    null,
    null,
    ticketTypeId,
    2);
  }
}