package com.nyxos.venueevents.api;

import com.nyxos.venueevents.application.VenueEventsService;
import com.nyxos.venueevents.domain.AccessAuthorizer;
import com.nyxos.venueevents.domain.AccessAuthorizer.RoleForbiddenException;
import com.nyxos.venueevents.domain.AccessAuthorizer.UnauthorizedException;
import com.nyxos.venueevents.domain.EventEntity;
import com.nyxos.venueevents.domain.Venue;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
public class VenueEventsController {
  private final VenueEventsService service;
  private final AccessAuthorizer authorizer;

  public VenueEventsController(VenueEventsService service, AccessAuthorizer authorizer) {
    this.service = service;
    this.authorizer = authorizer;
  }

  public record CreateVenueRequest(@NotBlank String name, @NotBlank String address, @NotBlank String city, @Min(1) int maxCapacity) {}
  public record CreateEventRequest(@NotNull UUID venueId, @NotBlank String name, String description, @NotNull Instant startsAt, @Min(1) int capacity) {}
  public record CancelEventRequest(String reason) {}
  public record ErrorResponse(String error) {}

  @GetMapping("/api/v1/venues")
  public List<Venue> listVenues() {
    return service.listVenues();
  }

  @PostMapping("/api/v1/venues")
  @ResponseStatus(HttpStatus.CREATED)
  public Venue createVenue(
      @RequestHeader(value = "Authorization", required = false) String authHeader,
      @Valid @RequestBody CreateVenueRequest req) {
    authorizer.requireRole(authHeader, "ADMIN", "OWNER");
    return service.createVenue(req.name(), req.address(), req.city(), req.maxCapacity());
  }

  @GetMapping("/api/v1/venue-events")
  public List<EventEntity> listEvents(@RequestParam(defaultValue = "false") boolean publishedOnly) {
    return service.listEvents(publishedOnly);
  }

  @PostMapping("/api/v1/venue-events")
  @ResponseStatus(HttpStatus.CREATED)
  public EventEntity createEvent(
      @RequestHeader(value = "Authorization", required = false) String authHeader,
      @Valid @RequestBody CreateEventRequest req) {
    authorizer.requireRole(authHeader, "MANAGER", "OWNER", "ADMIN");
    return service.createDraftEvent(req.venueId(), req.name(), req.description(), req.startsAt(), req.capacity());
  }

  @PostMapping("/api/v1/venue-events/{id}/publish")
  public EventEntity publishEvent(
      @RequestHeader(value = "Authorization", required = false) String authHeader,
      @PathVariable UUID id) {
    authorizer.requireRole(authHeader, "MANAGER", "OWNER", "ADMIN");
    return service.publishEvent(id);
  }

  @PostMapping("/api/v1/venue-events/{id}/cancel")
  public EventEntity cancelEvent(
      @RequestHeader(value = "Authorization", required = false) String authHeader,
      @PathVariable UUID id,
      @RequestBody(required = false) CancelEventRequest req) {
    authorizer.requireRole(authHeader, "MANAGER", "OWNER", "ADMIN");
    return service.cancelEvent(id, req != null ? req.reason() : null);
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

  @ExceptionHandler(NoSuchElementException.class)
  @ResponseStatus(HttpStatus.NOT_FOUND)
  public ErrorResponse handleNotFound(NoSuchElementException ex) {
    return new ErrorResponse(ex.getMessage());
  }

  @ExceptionHandler({IllegalArgumentException.class, IllegalStateException.class})
  @ResponseStatus(HttpStatus.BAD_REQUEST)
  public ErrorResponse handleBadRequest(RuntimeException ex) {
    return new ErrorResponse(ex.getMessage());
  }
}