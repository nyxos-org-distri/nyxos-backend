package com.nyxos.ticketing.api;

import com.nyxos.ticketing.application.TicketingService;
import com.nyxos.ticketing.domain.TicketReadModelRepository;
import com.nyxos.ticketing.infrastructure.IdentityJwtVerifier;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
public class TicketingController {
  private final TicketingService ticketingService;
  private final IdentityJwtVerifier jwtVerifier;

  public record CreateOrderRequest(@NotNull UUID ticketTypeId, @Min(1) @Max(10) int quantity) {}

  public TicketingController(TicketingService ticketingService, IdentityJwtVerifier jwtVerifier) {
    this.ticketingService = ticketingService;
    this.jwtVerifier = jwtVerifier;
  }

  @GetMapping("/api/v1/events/{eventId}/ticket-types")
  public List<TicketingService.TicketTypeView> listTicketTypes(@PathVariable("eventId") String eventId) {
    return ticketingService.listTicketTypes(eventId);
  }

  @PostMapping("/api/v1/orders")
  @ResponseStatus(HttpStatus.CREATED)
  public TicketingService.OrderResponse createOrder(
      @RequestHeader(value = "Authorization", required = false) String authHeader,
      @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
      @Valid @RequestBody CreateOrderRequest request) {
    IdentityJwtVerifier.AuthenticatedUser user = jwtVerifier.verifyBearer(authHeader);
    String key = (idempotencyKey == null || idempotencyKey.isBlank()) ? UUID.randomUUID().toString() : idempotencyKey;
    return ticketingService.createOrder(key, user.userId(), user.email(), request.ticketTypeId(), request.quantity());
  }

  @GetMapping("/api/v1/tickets/me")
  public List<TicketReadModelRepository.TicketReadView> myTickets(
      @RequestHeader(value = "Authorization", required = false) String authHeader) {
    IdentityJwtVerifier.AuthenticatedUser user = jwtVerifier.verifyBearer(authHeader);
    return ticketingService.getMyTickets(user.userId());
  }

  @PostMapping("/api/v1/tickets/{ticketId}/cancel")
  public TicketReadModelRepository.TicketReadView cancelTicket(
      @PathVariable("ticketId") UUID ticketId,
      @RequestHeader(value = "Authorization", required = false) String authHeader) {
    IdentityJwtVerifier.AuthenticatedUser user = jwtVerifier.verifyBearer(authHeader);
    boolean isAdmin = user.roles().contains("ADMIN") || user.roles().contains("MANAGER");
    return ticketingService.cancelTicket(ticketId, user.userId(), isAdmin);
  }
}