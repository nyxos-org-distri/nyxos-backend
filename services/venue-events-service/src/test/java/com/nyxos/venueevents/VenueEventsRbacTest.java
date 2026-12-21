package com.nyxos.venueevents;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.nyxos.venueevents.api.VenueEventsController;
import com.nyxos.venueevents.application.VenueEventsService;
import com.nyxos.venueevents.domain.AccessAuthorizer;
import com.nyxos.venueevents.domain.AccessAuthorizer.AuthenticatedUser;
import com.nyxos.venueevents.domain.AccessAuthorizer.RoleForbiddenException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class VenueEventsRbacTest {

  @Test
  void createVenue_rejectsManagerWithForbidden() {
    VenueEventsService service = mock(VenueEventsService.class);
    AccessAuthorizer authorizer = auth ->
        new AuthenticatedUser(UUID.randomUUID(), "manager@nyxos.io", List.of("MANAGER"));
    VenueEventsController controller = new VenueEventsController(service, authorizer);

    assertThrows(
        RoleForbiddenException.class,
        () -> controller.createVenue("Bearer fake", new VenueEventsController.CreateVenueRequest("Club", "Av 1", "Quito", 500)));

    verifyNoInteractions(service);
  }

  @Test
  void createEvent_allowsManagerRole() {
    VenueEventsService service = mock(VenueEventsService.class);
    UUID venueId = UUID.randomUUID();
    Instant startsAt = Instant.now().plusSeconds(3600);
    AccessAuthorizer authorizer = auth ->
        new AuthenticatedUser(UUID.randomUUID(), "manager@nyxos.io", List.of("MANAGER"));
    VenueEventsController controller = new VenueEventsController(service, authorizer);

    controller.createEvent("Bearer fake", new VenueEventsController.CreateEventRequest(venueId, "Neon Night", "DJ Set", startsAt, 300));

    verify(service).createDraftEvent(venueId, "Neon Night", "DJ Set", startsAt, 300);
  }
}