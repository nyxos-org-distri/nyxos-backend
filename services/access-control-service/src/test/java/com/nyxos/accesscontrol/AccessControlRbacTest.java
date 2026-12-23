package com.nyxos.accesscontrol;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.nyxos.accesscontrol.api.AccessControlController;
import com.nyxos.accesscontrol.application.AccessControlService;
import com.nyxos.accesscontrol.domain.AccessAuthorizer;
import com.nyxos.accesscontrol.domain.AccessAuthorizer.AuthenticatedUser;
import com.nyxos.accesscontrol.domain.AccessAuthorizer.RoleForbiddenException;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AccessControlRbacTest {

  @Test
  void scan_rejectsGuestRoleWithForbidden() {
    AccessControlService service = mock(AccessControlService.class);
    AccessAuthorizer authorizer = auth ->
        new AuthenticatedUser(UUID.randomUUID(), "guest@nyxos.io", List.of("GUEST"));
    AccessControlController controller = new AccessControlController(service, authorizer);

    assertThrows(
        RoleForbiddenException.class,
        () -> controller.scan("Bearer fake", new AccessControlController.ScanRequest("t-1", "qr-1", "GATE-01")));

    verifyNoInteractions(service);
  }

  @Test
  void scan_allowsDoorStaffRole() {
    AccessControlService service = mock(AccessControlService.class);
    AccessAuthorizer authorizer = auth ->
        new AuthenticatedUser(UUID.randomUUID(), "door@nyxos.io", List.of("DOOR_STAFF"));
    AccessControlController controller = new AccessControlController(service, authorizer);

    controller.scan("Bearer fake", new AccessControlController.ScanRequest("t-1", "qr-1", "GATE-01"));

    verify(service).scan("t-1", "qr-1", "GATE-01");
  }
}