package com.nyxos.identity.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nyxos.identity.domain.*;
import com.nyxos.identity.domain.IdentityExceptions.*;
import com.nyxos.identity.infrastructure.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
  public static final String TOPIC_USER_REGISTERED = "identity.user-registered.v1";
  public static final String TOPIC_LOGIN_FAILED = "identity.login-failed-repeatedly.v1";
  public static final String TOPIC_ROLE_CHANGED = "identity.role-changed.v1";
  public static final Set<String> VALID_ROLES = Set.of(
      "GUEST", "WAITER", "BARTENDER", "DOOR_STAFF", "CASHIER", "MANAGER", "OWNER", "ADMIN");

  private final DirectoryGateway directoryGateway;
  private final UserProfileRepository userRepository;
  private final RoleAssignmentRepository roleRepository;
  private final RefreshTokenRepository refreshTokenRepository;
  private final LoginAttemptRepository loginAttemptRepository;
  private final OutboxEventRepository outboxRepository;
  private final TokenIssuer jwtProvider;
  private final ObjectMapper objectMapper;
  private final long refreshTokenTtlSeconds;
  private final int lockoutThreshold;
  private final int lockoutWindowMinutes;

  public record AuthTokens(String accessToken, String refreshToken, String tokenType, long expiresIn, UUID userId, String email, List<String> roles) {}
  public record UserView(UUID id, String email, String displayName, String status, List<String> roles, Instant createdAt) {}

  public AuthService(
      DirectoryGateway directoryGateway,
      UserProfileRepository userRepository,
      RoleAssignmentRepository roleRepository,
      RefreshTokenRepository refreshTokenRepository,
      LoginAttemptRepository loginAttemptRepository,
      OutboxEventRepository outboxRepository,
      TokenIssuer jwtProvider,
      ObjectMapper objectMapper,
      @Value("${nyxos.jwt.refresh-token-ttl-seconds:604800}") long refreshTokenTtlSeconds,
      @Value("${nyxos.security.lockout-threshold:5}") int lockoutThreshold,
      @Value("${nyxos.security.lockout-window-minutes:15}") int lockoutWindowMinutes) {
    this.directoryGateway = directoryGateway;
    this.userRepository = userRepository;
    this.roleRepository = roleRepository;
    this.refreshTokenRepository = refreshTokenRepository;
    this.loginAttemptRepository = loginAttemptRepository;
    this.outboxRepository = outboxRepository;
    this.jwtProvider = jwtProvider;
    this.objectMapper = objectMapper;
    this.refreshTokenTtlSeconds = refreshTokenTtlSeconds;
    this.lockoutThreshold = lockoutThreshold;
    this.lockoutWindowMinutes = lockoutWindowMinutes;
  }

  @Transactional
  public UserView register(String email, String displayName, String rawPassword) {
    String normalizedEmail = email.toLowerCase().trim();
    if (userRepository.existsByEmail(normalizedEmail)) {
      throw new UserAlreadyExistsException("Email is already registered: " + normalizedEmail);
    }

    DirectoryGateway.DirectoryUser adUser = directoryGateway.createUser(normalizedEmail, displayName, rawPassword);
    UserProfile profile = userRepository.save(new UserProfile(UUID.randomUUID(), adUser.distinguishedName(), normalizedEmail, displayName));
    roleRepository.save(new RoleAssignment(profile.getId(), "GUEST", "SYSTEM"));

    List<String> roles = List.of("GUEST");
    saveOutbox(TOPIC_USER_REGISTERED, profile.getId().toString(), Map.of(
        "userId", profile.getId().toString(),
        "email", profile.getEmail(),
        "displayName", profile.getDisplayName(),
        "roles", roles,
        "registeredAt", Instant.now().toString()
    ));

    return new UserView(profile.getId(), profile.getEmail(), profile.getDisplayName(), profile.getStatus(), roles, profile.getCreatedAt());
  }

  @Transactional(noRollbackFor = InvalidCredentialsException.class)
  public AuthTokens login(String email, String rawPassword, String sourceIp) {
    String normalizedEmail = email.toLowerCase().trim();
    UserProfile profile = userRepository.findByEmail(normalizedEmail).orElse(null);

    try {
      directoryGateway.authenticate(normalizedEmail, rawPassword);
    } catch (InvalidCredentialsException ex) {
      loginAttemptRepository.save(new LoginAttempt(profile != null ? profile.getId() : null, normalizedEmail, false, sourceIp));
      long recentFailures = loginAttemptRepository.countByUsernameAndSucceededFalseAndOccurredAtAfter(
          normalizedEmail, Instant.now().minus(lockoutWindowMinutes, ChronoUnit.MINUTES));
      if (recentFailures >= lockoutThreshold) {
        saveOutbox(TOPIC_LOGIN_FAILED, normalizedEmail, Map.of(
            "userId", profile != null ? profile.getId().toString() : "unknown",
            "username", normalizedEmail,
            "ip", sourceIp == null ? "unknown" : sourceIp,
            "attempts", recentFailures,
            "windowMinutes", lockoutWindowMinutes,
            "occurredAt", Instant.now().toString()
        ));
      }
      throw ex;
    }

    if (profile == null) {
      throw new InvalidCredentialsException("User exists in directory but has no local profile");
    }

    loginAttemptRepository.save(new LoginAttempt(profile.getId(), normalizedEmail, true, sourceIp));
    return issueTokensFor(profile);
  }

  @Transactional
  public AuthTokens refresh(String rawRefreshToken) {
    String hash = sha256(rawRefreshToken);
    RefreshToken existing = refreshTokenRepository.findByTokenHash(hash)
        .orElseThrow(() -> new InvalidTokenException("Invalid refresh token"));
    if (!existing.isActive()) {
      throw new InvalidTokenException("Refresh token expired or revoked");
    }
    existing.revoke();
    refreshTokenRepository.save(existing);

    UserProfile profile = userRepository.findById(existing.getUserId())
        .orElseThrow(() -> new InvalidTokenException("User no longer exists"));
    return issueTokensFor(profile);
  }

  @Transactional
  public void logout(String rawRefreshToken) {
    refreshTokenRepository.findByTokenHash(sha256(rawRefreshToken)).ifPresent(token -> {
      token.revoke();
      refreshTokenRepository.save(token);
    });
  }

  @Transactional(readOnly = true)
  public UserView getProfile(UUID userId) {
    UserProfile profile = userRepository.findById(userId)
        .orElseThrow(() -> new InvalidTokenException("User profile not found"));
    List<String> roles = roleRepository.findByUserId(userId).stream().map(RoleAssignment::getRole).toList();
    return new UserView(profile.getId(), profile.getEmail(), profile.getDisplayName(), profile.getStatus(), roles, profile.getCreatedAt());
  }

  @Transactional(readOnly = true)
  public List<UserView> listUsers() {
    return userRepository.findAll().stream()
        .map(profile -> {
          List<String> roles = roleRepository.findByUserId(profile.getId())
              .stream().map(RoleAssignment::getRole).toList();
          return new UserView(
              profile.getId(),
              profile.getEmail(),
              profile.getDisplayName(),
              profile.getStatus(),
              roles,
              profile.getCreatedAt());
        })
        .toList();
  }

  @Transactional
  public UserView updateRoles(UUID targetUserId, List<String> newRoles, String changedBy) {
    if (newRoles == null || newRoles.isEmpty()) {
      throw new IllegalArgumentException("At least one role is required");
    }
    List<String> normalizedRoles = newRoles.stream()
        .map(r -> r.trim().toUpperCase())
        .distinct()
        .toList();
    for (String role : normalizedRoles) {
      if (!VALID_ROLES.contains(role)) {
        throw new IllegalArgumentException("Unsupported role: " + role);
      }
    }

    UserProfile profile = userRepository.findById(targetUserId)
        .orElseThrow(() -> new InvalidTokenException("Target user not found"));
    List<String> oldRoles = roleRepository.findByUserId(targetUserId).stream().map(RoleAssignment::getRole).toList();

    roleRepository.deleteByUserId(targetUserId);
    for (String role : normalizedRoles) {
      roleRepository.save(new RoleAssignment(targetUserId, role, changedBy));
    }

    saveOutbox(TOPIC_ROLE_CHANGED, targetUserId.toString(), Map.of(
        "userId", targetUserId.toString(),
        "oldRoles", oldRoles,
        "newRoles", normalizedRoles,
        "changedBy", changedBy,
        "changedAt", Instant.now().toString()
    ));

    return new UserView(profile.getId(), profile.getEmail(), profile.getDisplayName(), profile.getStatus(), normalizedRoles, profile.getCreatedAt());
  }

  private AuthTokens issueTokensFor(UserProfile profile) {
    List<String> roles = roleRepository.findByUserId(profile.getId()).stream().map(RoleAssignment::getRole).toList();
    String accessToken = jwtProvider.generateAccessToken(profile.getId(), profile.getEmail(), roles);
    String rawRefresh = UUID.randomUUID() + "." + UUID.randomUUID();
    refreshTokenRepository.save(new RefreshToken(profile.getId(), sha256(rawRefresh), Instant.now().plusSeconds(refreshTokenTtlSeconds)));
    return new AuthTokens(accessToken, rawRefresh, "Bearer", jwtProvider.getAccessTokenTtlSeconds(), profile.getId(), profile.getEmail(), roles);
  }

  private void saveOutbox(String topic, String key, Map<String, Object> body) {
    try {
      String json = objectMapper.writeValueAsString(body);
      outboxRepository.save(new OutboxEvent(topic, key, json));
    } catch (Exception e) {
      throw new IllegalStateException("Failed to serialize outbox payload", e);
    }
  }

  private String sha256(String input) {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      return HexFormat.of().formatHex(digest.digest(input.getBytes(StandardCharsets.UTF_8)));
    } catch (Exception e) {
      throw new IllegalStateException("SHA-256 unavailable", e);
    }
  }
}