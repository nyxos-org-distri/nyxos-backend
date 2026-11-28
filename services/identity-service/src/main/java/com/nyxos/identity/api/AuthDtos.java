package com.nyxos.identity.api;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

public final class AuthDtos {
  private AuthDtos() {}

  public record RegisterRequest(
      @Email @NotBlank String email,
      @NotBlank @Size(min = 2, max = 100) String displayName,
      @NotBlank @Size(min = 8, max = 128) String password) {}

  public record LoginRequest(
      @Email @NotBlank String email,
      @NotBlank String password) {}

  public record RefreshRequest(@NotBlank String refreshToken) {}

  public record LogoutRequest(@NotBlank String refreshToken) {}

  public record UpdateRolesRequest(@NotEmpty List<String> roles) {}
}