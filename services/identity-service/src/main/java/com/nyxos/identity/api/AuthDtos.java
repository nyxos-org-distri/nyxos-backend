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

  public record VerifiedRegisterRequest(
      @Email @NotBlank String email,
      @NotBlank @Size(min = 2, max = 80) String firstName,
      @NotBlank @Size(min = 2, max = 80) String lastName,
      @NotBlank @Size(min = 8, max = 25) String phoneNumber,
      @NotBlank @Size(min = 8, max = 128) String password,
      @NotBlank @Size(min = 6, max = 6) String otpCode) {}

  public record RequestOtpRequest(
      @NotBlank String target,
      @NotBlank String channel,
      @NotBlank String purpose) {}

  public record ForgotPasswordRequest(
      @NotBlank String identifier,
      @NotBlank String channel) {}

  public record ResetPasswordRequest(
      @NotBlank String identifier,
      @NotBlank String channel,
      @NotBlank @Size(min = 6, max = 6) String otpCode,
      @NotBlank @Size(min = 8, max = 128) String newPassword) {}

  public record UpdateProfileNameRequest(
      @NotBlank @Size(min = 2, max = 80) String firstName,
      @NotBlank @Size(min = 2, max = 80) String lastName) {}

  public record ChangePassword2FaRequest(
      @NotBlank String currentPassword,
      @NotBlank @Size(min = 8, max = 128) String newPassword,
      @NotBlank String channel,
      @NotBlank @Size(min = 6, max = 6) String otpCode) {}

  public record ChangeEmail2FaRequest(
      @Email @NotBlank String newEmail,
      @NotBlank @Size(min = 6, max = 6) String otpCode) {}

  public record ChangePhone2FaRequest(
      @NotBlank @Size(min = 8, max = 25) String newPhoneNumber,
      @NotBlank @Size(min = 6, max = 6) String otpCode) {}

  public record LoginRequest(
      @Email @NotBlank String email,
      @NotBlank String password) {}

  public record RefreshRequest(@NotBlank String refreshToken) {}

  public record LogoutRequest(@NotBlank String refreshToken) {}

  public record UpdateRolesRequest(@NotEmpty List<String> roles) {}
}