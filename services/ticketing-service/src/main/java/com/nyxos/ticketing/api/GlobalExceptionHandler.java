package com.nyxos.ticketing.api;

import com.nyxos.ticketing.domain.TicketingExceptions.*;
import java.time.Instant;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

  @ExceptionHandler(UnauthorizedException.class)
  @ResponseStatus(HttpStatus.UNAUTHORIZED)
  public Map<String, Object> handleUnauthorized(UnauthorizedException ex) {
    return error("UNAUTHORIZED", ex.getMessage());
  }

  @ExceptionHandler(ForbiddenException.class)
  @ResponseStatus(HttpStatus.FORBIDDEN)
  public Map<String, Object> handleForbidden(ForbiddenException ex) {
    return error("FORBIDDEN", ex.getMessage());
  }

  @ExceptionHandler(ResourceNotFoundException.class)
  @ResponseStatus(HttpStatus.NOT_FOUND)
  public Map<String, Object> handleNotFound(ResourceNotFoundException ex) {
    return error("NOT_FOUND", ex.getMessage());
  }

  @ExceptionHandler({SoldOutException.class, PaymentRejectedException.class})
  @ResponseStatus(HttpStatus.CONFLICT)
  public Map<String, Object> handleConflict(RuntimeException ex) {
    return error("CONFLICT", ex.getMessage());
  }

  private Map<String, Object> error(String code, String message) {
    return Map.of("error", code, "message", message, "timestamp", Instant.now().toString());
  }
}