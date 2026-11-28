package com.nyxos.ticketing.domain;

public final class TicketingExceptions {
  private TicketingExceptions() {}

  public static class SoldOutException extends RuntimeException {
    public SoldOutException(String message) { super(message); }
  }

  public static class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) { super(message); }
  }

  public static class UnauthorizedException extends RuntimeException {
    public UnauthorizedException(String message) { super(message); }
  }

  public static class ForbiddenException extends RuntimeException {
    public ForbiddenException(String message) { super(message); }
  }

  public static class PaymentRejectedException extends RuntimeException {
    public PaymentRejectedException(String message) { super(message); }
  }
}