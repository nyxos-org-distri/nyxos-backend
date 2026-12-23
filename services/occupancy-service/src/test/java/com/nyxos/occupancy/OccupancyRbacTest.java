package com.nyxos.occupancy;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.nyxos.occupancy.api.OccupancyController;
import com.nyxos.occupancy.application.OccupancyService;
import com.nyxos.occupancy.domain.AccessAuthorizer;
import com.nyxos.occupancy.domain.AccessAuthorizer.AuthenticatedUser;
import com.nyxos.occupancy.domain.AccessAuthorizer.RoleForbiddenException;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OccupancyRbacTest {

  @Test
  void updateThresholds_rejectsDoorStaffWithForbidden() {
    OccupancyService service = mock(OccupancyService.class);
    AccessAuthorizer authorizer = auth ->
        new AuthenticatedUser(UUID.randomUUID(), "door@nyxos.io", List.of("DOOR_STAFF"));
    OccupancyController controller = new OccupancyController(service, authorizer);

    assertThrows(
        RoleForbiddenException.class,
        () -> controller.updateThresholds("Bearer fake", "evt-1", new OccupancyController.UpdateThresholdsRequest(List.of(70, 90))));

    verifyNoInteractions(service);
  }

  @Test
  void getOccupancy_allowsDoorStaffRole() {
    OccupancyService service = mock(OccupancyService.class);
    AccessAuthorizer authorizer = auth ->
        new AuthenticatedUser(UUID.randomUUID(), "door@nyxos.io", List.of("DOOR_STAFF"));
    OccupancyController controller = new OccupancyController(service, authorizer);

    controller.getOccupancy("Bearer fake", "evt-1");

    verify(service).getSnapshot("evt-1");
  }
}