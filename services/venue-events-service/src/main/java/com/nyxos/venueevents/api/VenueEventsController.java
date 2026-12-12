package com.nyxos.venueevents.api;

import com.nyxos.venueevents.application.VenueEventsService;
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
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
public class VenueEventsController {
  private final VenueEventsService service;

  public VenueEventsController(VenueEventsService service) {
    this.service = service;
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
  public Venue createVenue(@Valid @RequestBody CreateVenueRequest req) {
    return service.createVenue(req.name(), req.address(), req.city(), req.maxCapacity());
  }

  @GetMapping("/api/v1/venue-events")
  public List<EventEntity> listEvents(@RequestParam(defaultValue = "false") boolean publishedOnly) {
    return service.listEvents(publishedOnly);
  }

  @PostMapping("/api/v1/venue-events")
  @ResponseStatus(HttpStatus.CREATED)
  public EventEntity createEvent(@Valid @RequestBody CreateEventRequest req) {
    return service.createDraftEvent(req.venueId(), req.name(), req.description(), req.startsAt(), req.capacity());
  }

  @PostMapping("/api/v1/venue-events/{id}/publish")
  public EventEntity publishEvent(@PathVariable UUID id) {
    return service.publishEvent(id);
  }

  @PostMapping("/api/v1/venue-events/{id}/cancel")
  public EventEntity cancelEvent(@PathVariable UUID id, @RequestBody(required = false) CancelEventRequest req) {
    return service.cancelEvent(id, req != null ? req.reason() : null);
  }

  @ExceptionHandler(NoSuchElementException.class)
  public ResponseEntity<ErrorResponse> handleNotFound(NoSuchElementException ex) {
    return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ErrorResponse(ex.getMessage()));
  }

  @ExceptionHandler({IllegalArgumentException.class, IllegalStateException.class})
  public ResponseEntity<ErrorResponse> handleBadRequest(RuntimeException ex) {
    return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new ErrorResponse(ex.getMessage()));
  }
}