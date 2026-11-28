package com.nyxos.identity.domain;

public final class IdentityExceptions {
  private IdentityExceptions() {}

  public static class InvalidCredentialsException extends RuntimeException {
    public InvalidCredentialsException(String message) { super(message); }
  }

  public static class UserAlreadyExistsException extends RuntimeException {
    public UserAlreadyExistsException(String message) { super(message); }
  }

  public static class DirectoryUnavailableException extends RuntimeException {
    public DirectoryUnavailableException(String message, Throwable cause) { super(message, cause); }
    public DirectoryUnavailableException(String message) { super(message); }
  }

  public static class InvalidTokenException extends RuntimeException {
    public InvalidTokenException(String message) { super(message); }
  }

  public static class ForbiddenOperationException extends RuntimeException {
    public ForbiddenOperationException(String message) { super(message); }
  }
}