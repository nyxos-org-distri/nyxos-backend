package com.nyxos.identity.api;

import com.nyxos.identity.api.AuthDtos.*;
import com.nyxos.identity.application.AuthService;
import com.nyxos.identity.domain.IdentityExceptions.ForbiddenOperationException;
import com.nyxos.identity.domain.IdentityExceptions.InvalidTokenException;
import com.nyxos.identity.infrastructure.JwtTokenProvider;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
public class AuthController {
  private final AuthService authService;
  private final JwtTokenProvider jwtProvider;

  public AuthController(AuthService authService, JwtTokenProvider jwtProvider) {
    this.authService = authService;
    this.jwtProvider = jwtProvider;
  }

  @PostMapping("/api/v1/auth/register")
  @ResponseStatus(HttpStatus.CREATED)
  public AuthService.UserView register(@Valid @RequestBody RegisterRequest request) {
    return authService.register(request.email(), request.displayName(), request.password());
  }

  @PostMapping("/api/v1/auth/login")
  public AuthService.AuthTokens login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
    return authService.login(request.email(), request.password(), httpRequest.getRemoteAddr());
  }

  @PostMapping("/api/v1/auth/refresh")
  public AuthService.AuthTokens refresh(@Valid @RequestBody RefreshRequest request) {
    return authService.refresh(request.refreshToken());
  }

  @PostMapping("/api/v1/auth/logout")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void logout(@Valid @RequestBody LogoutRequest request) {
    authService.logout(request.refreshToken());
  }

  @GetMapping("/api/v1/users/me")
  public AuthService.UserView me(@RequestHeader(value = "Authorization", required = false) String authHeader) {
    JwtTokenProvider.TokenPrincipal principal = requirePrincipal(authHeader);
    return authService.getProfile(principal.userId());
  }

  @GetMapping("/api/v1/users")
  public List<AuthService.UserView> listUsers(
      @RequestHeader(value = "Authorization", required = false) String authHeader) {
    JwtTokenProvider.TokenPrincipal principal = requirePrincipal(authHeader);
    if (!hasAnyRole(principal.roles(), "ADMIN", "OWNER")) {
      throw new ForbiddenOperationException("ADMIN or OWNER role is required");
    }
    return authService.listUsers();
  }

  @PutMapping("/api/v1/users/{id}/roles")
  public AuthService.UserView updateRoles(
      @PathVariable("id") UUID targetUserId,
      @RequestHeader(value = "Authorization", required = false) String authHeader,
      @Valid @RequestBody UpdateRolesRequest request) {
    JwtTokenProvider.TokenPrincipal principal = requirePrincipal(authHeader);
    if (!hasAnyRole(principal.roles(), "ADMIN", "OWNER")) {
      throw new ForbiddenOperationException("ADMIN or OWNER role is required");
    }
    boolean assignsPrivilegedRole = request.roles().stream()
        .map(String::toUpperCase)
        .anyMatch(role -> role.equals("ADMIN") || role.equals("OWNER"));
    if (assignsPrivilegedRole && !principal.roles().contains("ADMIN")) {
      throw new ForbiddenOperationException("Only ADMIN can assign ADMIN or OWNER roles");
    }
    return authService.updateRoles(targetUserId, request.roles(), principal.email());
  }

  @GetMapping("/.well-known/jwks.json")
  public Map<String, Object> jwks() {
    return jwtProvider.getJwks();
  }

  private JwtTokenProvider.TokenPrincipal requirePrincipal(String authHeader) {
    if (authHeader == null || !authHeader.startsWith("Bearer ")) {
      throw new InvalidTokenException("Missing Bearer token");
    }
    return jwtProvider.validateToken(authHeader.substring(7));
  }

  private boolean hasAnyRole(List<String> userRoles, String... allowedRoles) {
    if (userRoles == null) return false;
    for (String allowed : allowedRoles) {
      if (userRoles.contains(allowed)) return true;
    }
    return false;
  }
}