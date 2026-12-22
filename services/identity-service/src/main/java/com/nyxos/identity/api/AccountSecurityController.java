package com.nyxos.identity.api;

import com.nyxos.identity.api.AuthDtos.*;
import com.nyxos.identity.application.AccountSecurityService;
import com.nyxos.identity.domain.IdentityExceptions.InvalidTokenException;
import com.nyxos.identity.infrastructure.JwtTokenProvider;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
public class AccountSecurityController {
  private final AccountSecurityService securityService;
  private final JwtTokenProvider jwtProvider;

  public AccountSecurityController(
      AccountSecurityService securityService, JwtTokenProvider jwtProvider) {
    this.securityService = securityService;
    this.jwtProvider = jwtProvider;
  }

  @PostMapping("/api/v1/auth/otp/request")
  @ResponseStatus(HttpStatus.ACCEPTED)
  public AccountSecurityService.OtpDispatchView requestRegistrationOtp(
      @Valid @RequestBody RequestOtpRequest request) {
    return securityService.requestOtp(request.target(), request.channel(), request.purpose());
  }

  @PostMapping("/api/v1/auth/register/verified")
  @ResponseStatus(HttpStatus.CREATED)
  public AccountSecurityService.ProfileView registerVerified(
      @Valid @RequestBody VerifiedRegisterRequest request) {
    return securityService.registerVerified(
        request.email(),
        request.firstName(),
        request.lastName(),
        request.phoneNumber(),
        request.password(),
        request.otpCode());
  }

  @PostMapping("/api/v1/auth/password/forgot")
  @ResponseStatus(HttpStatus.ACCEPTED)
  public AccountSecurityService.OtpDispatchView forgotPassword(
      @Valid @RequestBody ForgotPasswordRequest request) {
    return securityService.requestPasswordReset(request.identifier(), request.channel());
  }

  @PostMapping("/api/v1/auth/password/reset")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
    securityService.resetPassword(
        request.identifier(), request.channel(), request.otpCode(), request.newPassword());
  }

  @GetMapping("/api/v1/users/me/profile")
  public AccountSecurityService.ProfileView getMyProfile(
      @RequestHeader(value = "Authorization", required = false) String authHeader) {
    JwtTokenProvider.TokenPrincipal principal = requirePrincipal(authHeader);
    return securityService.getFullProfile(principal.userId());
  }

  @PutMapping("/api/v1/users/me/profile")
  public AccountSecurityService.ProfileView updateMyName(
      @RequestHeader(value = "Authorization", required = false) String authHeader,
      @Valid @RequestBody UpdateProfileNameRequest request) {
    JwtTokenProvider.TokenPrincipal principal = requirePrincipal(authHeader);
    return securityService.updateBasicName(principal.userId(), request.firstName(), request.lastName());
  }

  @PutMapping("/api/v1/users/me/password")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void changePassword(
      @RequestHeader(value = "Authorization", required = false) String authHeader,
      @Valid @RequestBody ChangePassword2FaRequest request) {
    JwtTokenProvider.TokenPrincipal principal = requirePrincipal(authHeader);
    securityService.changePasswordWith2Fa(
        principal.userId(),
        request.currentPassword(),
        request.newPassword(),
        request.channel(),
        request.otpCode());
  }

  @PutMapping("/api/v1/users/me/email")
  public AccountSecurityService.ProfileView changeEmail(
      @RequestHeader(value = "Authorization", required = false) String authHeader,
      @Valid @RequestBody ChangeEmail2FaRequest request) {
    JwtTokenProvider.TokenPrincipal principal = requirePrincipal(authHeader);
    return securityService.updateEmailWith2Fa(principal.userId(), request.newEmail(), request.otpCode());
  }

  @PutMapping("/api/v1/users/me/phone")
  public AccountSecurityService.ProfileView changePhone(
      @RequestHeader(value = "Authorization", required = false) String authHeader,
      @Valid @RequestBody ChangePhone2FaRequest request) {
    JwtTokenProvider.TokenPrincipal principal = requirePrincipal(authHeader);
    return securityService.updatePhoneWith2Fa(
        principal.userId(), request.newPhoneNumber(), request.otpCode());
  }

  private JwtTokenProvider.TokenPrincipal requirePrincipal(String authHeader) {
    if (authHeader == null || !authHeader.startsWith("Bearer ")) {
      throw new InvalidTokenException("Missing Bearer token");
    }
    return jwtProvider.validateToken(authHeader.substring(7));
  }
}