package com.nyxos.identity.api;

import com.nyxos.identity.domain.IdentityExceptions.*;
import java.time.Instant;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

  @ExceptionHandler({InvalidCredentialsException.class, InvalidTokenException.class})
  @ResponseStatus(HttpStatus.UNAUTHORIZED)
  public Map<String, Object> handleUnauthorized(RuntimeException ex) {
    return error("UNAUTHORIZED", ex.getMessage());
  }

  @ExceptionHandler(UserAlreadyExistsException.class)
  @ResponseStatus(HttpStatus.CONFLICT)
  public Map<String, Object> handleConflict(UserAlreadyExistsException ex) {
    return error("CONFLICT", ex.getMessage());
  }

  @ExceptionHandler(ForbiddenOperationException.class)
  @ResponseStatus(HttpStatus.FORBIDDEN)
  public Map<String, Object> handleForbidden(ForbiddenOperationException ex) {
    return error("FORBIDDEN", ex.getMessage());
  }

  @ExceptionHandler(DirectoryUnavailableException.class)
  @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
  public Map<String, Object> handleDirectoryDown(DirectoryUnavailableException ex) {
    return error("DIRECTORY_UNAVAILABLE", ex.getMessage());
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  @ResponseStatus(HttpStatus.BAD_REQUEST)
  public Map<String, Object> handleValidation(MethodArgumentNotValidException ex) {
    return error("VALIDATION_ERROR", "Invalid request payload");
  }

  private Map<String, Object> error(String code, String message) {
    return Map.of("error", code, "message", message, "timestamp", Instant.now().toString());
  }
}