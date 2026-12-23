package com.nyxos.identity.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nyxos.identity.domain.*;
import com.nyxos.identity.domain.IdentityExceptions.*;
import com.nyxos.identity.infrastructure.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountSecurityService {
  public static final String TOPIC_OTP_REQUESTED = "identity.otp-requested.v1";
  public static final String TOPIC_PASSWORD_CHANGED = "identity.password-changed.v1";
  public static final Set<String> ALLOWED_CHANNELS = Set.of("EMAIL", "WHATSAPP");
  public static final Set<String> ALLOWED_PURPOSES = Set.of(
      "REGISTER", "PASSWORD_RESET", "PASSWORD_CHANGE", "EMAIL_CHANGE", "PHONE_CHANGE");

  private static final SecureRandom RANDOM = new SecureRandom();

  private final DirectoryGateway directoryGateway;
  private final UserProfileRepository userRepository;
  private final RoleAssignmentRepository roleRepository;
  private final OtpChallengeRepository otpRepository;
  private final OutboxEventRepository outboxRepository;
  private final ObjectMapper objectMapper;
  private final long otpTtlSeconds;
  private final String bootstrapAdminEmail;

  public record OtpDispatchView(UUID challengeId, String channel, String purpose, long expiresInSeconds) {}

  public record ProfileView(
      UUID id,
      String email,
      String displayName,
      String firstName,
      String lastName,
      String phoneNumber,
      boolean emailVerified,
      boolean phoneVerified,
      String status,
      List<String> roles,
      Instant createdAt) {}

  public AccountSecurityService(
      DirectoryGateway directoryGateway,
      UserProfileRepository userRepository,
      RoleAssignmentRepository roleRepository,
      OtpChallengeRepository otpRepository,
      OutboxEventRepository outboxRepository,
      ObjectMapper objectMapper,
      @Value("${nyxos.security.otp-ttl-seconds:300}") long otpTtlSeconds,
      @Value("${nyxos.security.bootstrap-admin-email:}") String bootstrapAdminEmail) {
    this.directoryGateway = directoryGateway;
    this.userRepository = userRepository;
    this.roleRepository = roleRepository;
    this.otpRepository = otpRepository;
    this.outboxRepository = outboxRepository;
    this.objectMapper = objectMapper;
    this.otpTtlSeconds = otpTtlSeconds;
    this.bootstrapAdminEmail = bootstrapAdminEmail == null ? "" : bootstrapAdminEmail.trim().toLowerCase();
  }

  @Transactional
  public OtpDispatchView requestOtp(String rawTarget, String rawChannel, String rawPurpose) {
    String target = normalizeTarget(rawTarget);
    String channel = rawChannel.trim().toUpperCase();
    String purpose = rawPurpose.trim().toUpperCase();

    if (!ALLOWED_CHANNELS.contains(channel)) {
      throw new IllegalArgumentException("Unsupported OTP channel: " + channel);
    }
    if (!ALLOWED_PURPOSES.contains(purpose)) {
      throw new IllegalArgumentException("Unsupported OTP purpose: " + purpose);
    }

    String code = String.format("%06d", RANDOM.nextInt(1_000_000));
    UUID challengeId = UUID.randomUUID();
    Instant expiresAt = Instant.now().plusSeconds(otpTtlSeconds);

    otpRepository.save(new OtpChallenge(challengeId, target, channel, purpose, sha256(code), expiresAt));

    saveOutbox(TOPIC_OTP_REQUESTED, target, Map.of(
        "challengeId", challengeId.toString(),
        "target", target,
        "channel", channel,
        "purpose", purpose,
        "code", code,
        "expiresInSeconds", otpTtlSeconds,
        "requestedAt", Instant.now().toString()
    ));

    return new OtpDispatchView(challengeId, channel, purpose, otpTtlSeconds);
  }

  @Transactional
  public ProfileView registerVerified(
      String email,
      String firstName,
      String lastName,
      String phoneNumber,
      String rawPassword,
      String otpCode) {
    String normalizedEmail = email.toLowerCase().trim();
    if (userRepository.existsByEmail(normalizedEmail)) {
      throw new UserAlreadyExistsException("Email is already registered: " + normalizedEmail);
    }

    verifyAndConsumeOtp(normalizedEmail, "REGISTER", otpCode);

    String cleanFirst = firstName.trim();
    String cleanLast = lastName.trim();
    String displayName = (cleanFirst + " " + cleanLast).trim();
    String cleanPhone = phoneNumber.trim();

    DirectoryGateway.DirectoryUser adUser = directoryGateway.createUser(normalizedEmail, displayName, rawPassword);
    UserProfile profile = userRepository.save(new UserProfile(
        UUID.randomUUID(),
        adUser.distinguishedName(),
        normalizedEmail,
        displayName,
        cleanFirst,
        cleanLast,
        cleanPhone,
        true));

    List<String> roles = new ArrayList<>();
    roleRepository.save(new RoleAssignment(profile.getId(), "GUEST", "SYSTEM"));
    roles.add("GUEST");

    if (!bootstrapAdminEmail.isBlank() && bootstrapAdminEmail.equals(normalizedEmail)) {
      roleRepository.save(new RoleAssignment(profile.getId(), "ADMIN", "BOOTSTRAP"));
      roles.add("ADMIN");
    }

    Map<String, Object> eventPayload = new LinkedHashMap<>();
    eventPayload.put("userId", profile.getId().toString());
    eventPayload.put("email", profile.getEmail());
    eventPayload.put("displayName", profile.getDisplayName());
    eventPayload.put("firstName", cleanFirst);
    eventPayload.put("lastName", cleanLast);
    eventPayload.put("phoneNumber", cleanPhone);
    eventPayload.put("emailVerified", true);
    eventPayload.put("roles", roles);
    eventPayload.put("registeredAt", Instant.now().toString());

    saveOutbox(AuthService.TOPIC_USER_REGISTERED, profile.getId().toString(), eventPayload);
    return toProfileView(profile, roles);
  }

  @Transactional
  public OtpDispatchView requestPasswordReset(String identifier, String channel) {
    UserProfile profile = resolveUserByIdentifier(identifier);
    String normalizedChannel = channel.trim().toUpperCase();
    String target = "WHATSAPP".equals(normalizedChannel)
        ? requirePhone(profile)
        : profile.getEmail();
    return requestOtp(target, normalizedChannel, "PASSWORD_RESET");
  }

  @Transactional
  public void resetPassword(String identifier, String channel, String otpCode, String newRawPassword) {
    UserProfile profile = resolveUserByIdentifier(identifier);
    String normalizedChannel = channel.trim().toUpperCase();
    String target = "WHATSAPP".equals(normalizedChannel)
        ? requirePhone(profile)
        : profile.getEmail();

    verifyAndConsumeOtp(target, "PASSWORD_RESET", otpCode);
    directoryGateway.updatePassword(profile.getEmail(), newRawPassword);

    saveOutbox(TOPIC_PASSWORD_CHANGED, profile.getId().toString(), Map.of(
        "userId", profile.getId().toString(),
        "email", profile.getEmail(),
        "phoneNumber", profile.getPhoneNumber() == null ? "" : profile.getPhoneNumber(),
        "method", "OTP_" + normalizedChannel,
        "changedAt", Instant.now().toString()
    ));
  }

  @Transactional(readOnly = true)
  public ProfileView getFullProfile(UUID userId) {
    UserProfile profile = userRepository.findById(userId)
        .orElseThrow(() -> new InvalidTokenException("User profile not found"));
    List<String> roles = roleRepository.findByUserId(userId).stream().map(RoleAssignment::getRole).toList();
    return toProfileView(profile, roles);
  }

  @Transactional
  public ProfileView updateBasicName(UUID userId, String firstName, String lastName) {
    UserProfile profile = userRepository.findById(userId)
        .orElseThrow(() -> new InvalidTokenException("User profile not found"));
    profile.updateContactName(firstName.trim(), lastName.trim());
    userRepository.save(profile);
    List<String> roles = roleRepository.findByUserId(userId).stream().map(RoleAssignment::getRole).toList();
    return toProfileView(profile, roles);
  }

  @Transactional
  public void changePasswordWith2Fa(UUID userId, String currentPassword, String newPassword, String channel, String otpCode) {
    UserProfile profile = userRepository.findById(userId)
        .orElseThrow(() -> new InvalidTokenException("User profile not found"));
    directoryGateway.authenticate(profile.getEmail(), currentPassword);

    String normalizedChannel = channel.trim().toUpperCase();
    String target = "WHATSAPP".equals(normalizedChannel) ? requirePhone(profile) : profile.getEmail();
    verifyAndConsumeOtp(target, "PASSWORD_CHANGE", otpCode);

    directoryGateway.updatePassword(profile.getEmail(), newPassword);
    saveOutbox(TOPIC_PASSWORD_CHANGED, profile.getId().toString(), Map.of(
        "userId", profile.getId().toString(),
        "email", profile.getEmail(),
        "method", "2FA_" + normalizedChannel,
        "changedAt", Instant.now().toString()
    ));
  }

  @Transactional
  public ProfileView updateEmailWith2Fa(UUID userId, String newEmail, String otpCode) {
    String normalizedNew = newEmail.toLowerCase().trim();
    if (userRepository.existsByEmail(normalizedNew)) {
      throw new UserAlreadyExistsException("Email is already registered: " + normalizedNew);
    }
    UserProfile profile = userRepository.findById(userId)
        .orElseThrow(() -> new InvalidTokenException("User profile not found"));

    verifyAndConsumeOtp(normalizedNew, "EMAIL_CHANGE", otpCode);
    profile.updateEmail(normalizedNew, true);
    userRepository.save(profile);

    List<String> roles = roleRepository.findByUserId(userId).stream().map(RoleAssignment::getRole).toList();
    return toProfileView(profile, roles);
  }

  @Transactional
  public ProfileView updatePhoneWith2Fa(UUID userId, String newPhoneNumber, String otpCode) {
    String normalizedPhone = newPhoneNumber.trim();
    UserProfile profile = userRepository.findById(userId)
        .orElseThrow(() -> new InvalidTokenException("User profile not found"));

    verifyAndConsumeOtp(normalizedPhone, "PHONE_CHANGE", otpCode);
    profile.updatePhoneNumber(normalizedPhone, true);
    userRepository.save(profile);

    List<String> roles = roleRepository.findByUserId(userId).stream().map(RoleAssignment::getRole).toList();
    return toProfileView(profile, roles);
  }

  private void verifyAndConsumeOtp(String target, String purpose, String rawCode) {
    if (rawCode == null || rawCode.isBlank()) {
      throw new IllegalArgumentException("OTP verification code is required");
    }
    String normalizedTarget = normalizeTarget(target);
    OtpChallenge challenge = otpRepository
        .findTopByTargetAndPurposeOrderByCreatedAtDesc(normalizedTarget, purpose.toUpperCase())
        .orElseThrow(() -> new IllegalArgumentException("No active OTP challenge found for " + purpose));

    if (!challenge.isUsable(Instant.now())) {
      throw new IllegalArgumentException("OTP code has expired or was already used");
    }
    if (!challenge.getCodeHash().equals(sha256(rawCode.trim()))) {
      throw new IllegalArgumentException("Invalid OTP verification code");
    }

    challenge.markConsumed();
    otpRepository.save(challenge);
  }

  private UserProfile resolveUserByIdentifier(String identifier) {
    String clean = identifier.trim();
    return userRepository.findByEmail(clean.toLowerCase())
        .or(() -> userRepository.findAll().stream()
            .filter(u -> u.getPhoneNumber() != null && u.getPhoneNumber().equals(clean))
            .findFirst())
        .orElseThrow(() -> new InvalidTokenException("Account not found for identifier"));
  }

  private String requirePhone(UserProfile profile) {
    if (profile.getPhoneNumber() == null || profile.getPhoneNumber().isBlank()) {
      throw new IllegalArgumentException("User does not have a registered WhatsApp phone number");
    }
    return profile.getPhoneNumber();
  }

  private String normalizeTarget(String target) {
    return target.trim().toLowerCase();
  }

  private ProfileView toProfileView(UserProfile profile, List<String> roles) {
    return new ProfileView(
        profile.getId(),
        profile.getEmail(),
        profile.getDisplayName(),
        profile.getFirstName(),
        profile.getLastName(),
        profile.getPhoneNumber(),
        profile.isEmailVerified(),
        profile.isPhoneVerified(),
        profile.getStatus(),
        roles,
        profile.getCreatedAt());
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