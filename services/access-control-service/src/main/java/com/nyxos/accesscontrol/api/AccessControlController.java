package com.nyxos.accesscontrol.api;

import com.nyxos.accesscontrol.application.AccessControlService;
import com.nyxos.accesscontrol.domain.AccessAuthorizer;
import com.nyxos.accesscontrol.domain.AccessAuthorizer.RoleForbiddenException;
import com.nyxos.accesscontrol.domain.AccessAuthorizer.UnauthorizedException;
import com.nyxos.accesscontrol.domain.ScanDecision;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/access")
public class AccessControlController {
  private final AccessControlService service;
  private final AccessAuthorizer authorizer;

  public AccessControlController(AccessControlService service, AccessAuthorizer authorizer) {
    this.service = service;
    this.authorizer = authorizer;
  }

  public record ScanRequest(String ticketId, String qrPayload, String gateId) {}
  public record ErrorResponse(String error) {}

  @PostMapping("/scan")
  public ScanDecision scan(
      @RequestHeader(value = "Authorization", required = false) String authHeader,
      @RequestBody ScanRequest req) {
    authorizer.requireRole(authHeader, "DOOR_STAFF", "MANAGER", "OWNER", "ADMIN");
    return service.scan(req.ticketId(), req.qrPayload(), req.gateId());
  }

  @GetMapping("/logs")
  public List<ScanDecision> logs(
      @RequestHeader(value = "Authorization", required = false) String authHeader) {
    authorizer.requireRole(authHeader, "DOOR_STAFF", "MANAGER", "OWNER", "ADMIN");
    return service.recentScans();
  }

  @GetMapping("/replica/stats")
  public Map<String, Long> stats(
      @RequestHeader(value = "Authorization", required = false) String authHeader) {
    authorizer.requireRole(authHeader, "DOOR_STAFF", "MANAGER", "OWNER", "ADMIN");
    return service.stats();
  }

  @ExceptionHandler(UnauthorizedException.class)
  @ResponseStatus(HttpStatus.UNAUTHORIZED)
  public ErrorResponse handleUnauthorized(UnauthorizedException ex) {
    return new ErrorResponse(ex.getMessage());
  }

  @ExceptionHandler(RoleForbiddenException.class)
  @ResponseStatus(HttpStatus.FORBIDDEN)
  public ErrorResponse handleForbidden(RoleForbiddenException ex) {
    return new ErrorResponse(ex.getMessage());
  }
}