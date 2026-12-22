package com.nyxos.ticketing.api;

import com.nyxos.ticketing.application.TicketingService;
import com.nyxos.ticketing.domain.TicketReadModelRepository;
import com.nyxos.ticketing.domain.TokenVerifier;
import com.nyxos.ticketing.domain.TokenVerifier.AuthenticatedUser;
import com.nyxos.ticketing.domain.TokenVerifier.RoleForbiddenException;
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
  private final TokenVerifier tokenVerifier;

  public record CreateOrderRequest(
      @NotNull UUID ticketTypeId,
      @Min(1) @Max(10) int quantity,
      String buyerName,
      String buyerPhone) {
    public CreateOrderRequest(UUID ticketTypeId, int quantity) {
      this(ticketTypeId, quantity, null, null);
    }
  }

  public record ErrorResponse(String error) {}

  public TicketingController(TicketingService ticketingService, TokenVerifier tokenVerifier) {
    this.ticketingService = ticketingService;
    this.tokenVerifier = tokenVerifier;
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
    AuthenticatedUser user = tokenVerifier.requireRole(authHeader, "GUEST", "CASHIER", "MANAGER", "OWNER", "ADMIN");
    String key = (idempotencyKey == null || idempotencyKey.isBlank()) ? UUID.randomUUID().toString() : idempotencyKey;
    return ticketingService.createOrder(
        key,
        user.userId(),
        user.email(),
        request.buyerName(),
        request.buyerPhone(),
        request.ticketTypeId(),
        request.quantity());
  }

  @GetMapping("/api/v1/tickets/me")
  public List<TicketReadModelRepository.TicketReadView> myTickets(
      @RequestHeader(value = "Authorization", required = false) String authHeader) {
    AuthenticatedUser user = tokenVerifier.verifyBearer(authHeader);
    return ticketingService.getMyTickets(user.userId());
  }

  @PostMapping("/api/v1/tickets/{ticketId}/cancel")
  public TicketReadModelRepository.TicketReadView cancelTicket(
      @PathVariable("ticketId") UUID ticketId,
      @RequestHeader(value = "Authorization", required = false) String authHeader) {
    AuthenticatedUser user = tokenVerifier.requireRole(authHeader, "GUEST", "MANAGER", "OWNER", "ADMIN");
    boolean isAdmin = user.hasAnyRole("ADMIN", "MANAGER", "OWNER");
    return ticketingService.cancelTicket(ticketId, user.userId(), isAdmin);
  }

  @ExceptionHandler(RoleForbiddenException.class)
  @ResponseStatus(HttpStatus.FORBIDDEN)
  public ErrorResponse handleForbidden(RoleForbiddenException ex) {
    return new ErrorResponse(ex.getMessage());
  }
}