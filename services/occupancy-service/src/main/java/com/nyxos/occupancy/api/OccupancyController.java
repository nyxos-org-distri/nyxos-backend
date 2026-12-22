package com.nyxos.occupancy.api;

import com.nyxos.occupancy.application.OccupancyService;
import com.nyxos.occupancy.domain.AccessAuthorizer;
import com.nyxos.occupancy.domain.AccessAuthorizer.RoleForbiddenException;
import com.nyxos.occupancy.domain.AccessAuthorizer.UnauthorizedException;
import com.nyxos.occupancy.domain.OccupancySnapshot;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/occupancy")
public class OccupancyController {
  private final OccupancyService service;
  private final AccessAuthorizer authorizer;

  public OccupancyController(OccupancyService service, AccessAuthorizer authorizer) {
    this.service = service;
    this.authorizer = authorizer;
  }

  public record UpdateThresholdsRequest(@NotEmpty List<Integer> thresholds) {}
  public record ErrorResponse(String error) {}

  @GetMapping("/{eventId}")
  public OccupancySnapshot getOccupancy(
      @RequestHeader(value = "Authorization", required = false) String authHeader,
      @PathVariable("eventId") String eventId) {
    authorizer.requireRole(authHeader, "DOOR_STAFF", "MANAGER", "OWNER", "ADMIN");
    return service.getSnapshot(eventId);
  }

  @GetMapping("/{eventId}/zones")
  public Map<String, Long> getZones(
      @RequestHeader(value = "Authorization", required = false) String authHeader,
      @PathVariable("eventId") String eventId) {
    authorizer.requireRole(authHeader, "MANAGER", "OWNER", "ADMIN");
    return service.getSnapshot(eventId).zones();
  }

  @PutMapping("/{eventId}/thresholds")
  public OccupancySnapshot updateThresholds(
      @RequestHeader(value = "Authorization", required = false) String authHeader,
      @PathVariable("eventId") String eventId,
      @Valid @RequestBody UpdateThresholdsRequest request) {
    authorizer.requireRole(authHeader, "MANAGER", "OWNER", "ADMIN");
    return service.updateThresholds(eventId, request.thresholds());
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

  @ExceptionHandler(IllegalArgumentException.class)
  @ResponseStatus(HttpStatus.BAD_REQUEST)
  public ErrorResponse handleBadRequest(IllegalArgumentException ex) {
    return new ErrorResponse(ex.getMessage());
  }
}