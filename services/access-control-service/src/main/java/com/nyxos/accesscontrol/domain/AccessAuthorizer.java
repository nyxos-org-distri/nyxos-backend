package com.nyxos.accesscontrol.domain;

import java.util.List;
import java.util.UUID;

/**
 * Domain port for JWT authentication and role-based access control (SOLID DIP).
 */
public interface AccessAuthorizer {

  record AuthenticatedUser(UUID userId, String email, List<String> roles) {
    public boolean hasAnyRole(String... allowedRoles) {
      if (roles == null || roles.isEmpty()) {
        return false;
      }
      for (String allowed : allowedRoles) {
        if (roles.contains(allowed)) {
          return true;
        }
      }
      return false;
    }
  }

  class UnauthorizedException extends RuntimeException {
    public UnauthorizedException(String message) {
      super(message);
    }
  }

  class RoleForbiddenException extends RuntimeException {
    public RoleForbiddenException(String message) {
      super(message);
    }
  }

  AuthenticatedUser verifyBearer(String authHeader);

  default AuthenticatedUser requireRole(String authHeader, String... allowedRoles) {
    AuthenticatedUser user = verifyBearer(authHeader);
    if (!user.hasAnyRole(allowedRoles)) {
      throw new RoleForbiddenException(
          "Access denied. Required role: " + String.join(" or ", allowedRoles));
    }
    return user;
  }
}