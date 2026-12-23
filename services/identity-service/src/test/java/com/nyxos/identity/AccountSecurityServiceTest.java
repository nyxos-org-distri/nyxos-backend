package com.nyxos.identity;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nyxos.identity.application.AccountSecurityService;
import com.nyxos.identity.domain.*;
import com.nyxos.identity.infrastructure.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class AccountSecurityServiceTest {

  private DirectoryGateway directoryGateway;
  private UserProfileRepository userRepository;
  private RoleAssignmentRepository roleRepository;
  private OtpChallengeRepository otpRepository;
  private OutboxEventRepository outboxRepository;
  private AccountSecurityService service;

  @BeforeEach
  void setUp() {
    directoryGateway = mock(DirectoryGateway.class);
    userRepository = mock(UserProfileRepository.class);
    roleRepository = mock(RoleAssignmentRepository.class);
    otpRepository = mock(OtpChallengeRepository.class);
    outboxRepository = mock(OutboxEventRepository.class);
    service = new AccountSecurityService(
        directoryGateway,
        userRepository,
        roleRepository,
        otpRepository,
        outboxRepository,
        new ObjectMapper(),
        300,
        "admin@nyxos.io");
  }

  @Test
  void registerVerified_validatesOtpGrantsBootstrapAdminAndEmitsWhatsappWelcomeEvent() {
    String email = "admin@nyxos.io";
    OtpChallenge validChallenge = new OtpChallenge(
        UUID.randomUUID(), email, "EMAIL", "REGISTER", sha256("123456"), Instant.now().plusSeconds(300));

    when(userRepository.existsByEmail(email)).thenReturn(false);
    when(otpRepository.findTopByTargetAndPurposeOrderByCreatedAtDesc(email, "REGISTER"))
        .thenReturn(Optional.of(validChallenge));
    when(directoryGateway.createUser(eq(email), eq("Davinson Diaz"), eq("NyxosPass2026!")))
        .thenReturn(new DirectoryGateway.DirectoryUser("CN=Davinson,DC=nyxos", "davinson", List.of()));
    when(userRepository.save(any(UserProfile.class))).thenAnswer(inv -> inv.getArgument(0));

    AccountSecurityService.ProfileView result = service.registerVerified(
        email, "Davinson", "Diaz", "+593991234567", "NyxosPass2026!", "123456");

    assertEquals("Davinson Diaz", result.displayName());
    assertEquals("+593991234567", result.phoneNumber());
    assertTrue(result.emailVerified());
    assertTrue(result.roles().contains("ADMIN"));
    assertTrue(result.roles().contains("GUEST"));

    ArgumentCaptor<OutboxEvent> outboxCaptor = ArgumentCaptor.forClass(OutboxEvent.class);
    verify(outboxRepository).save(outboxCaptor.capture());
    assertTrue(outboxCaptor.getValue().getPayload().contains("+593991234567"));
  }

  @Test
  void resetPassword_viaWhatsappOtpUpdatesDirectoryPassword() {
    UserProfile profile = new UserProfile(
        UUID.randomUUID(), "CN=Guest,DC=nyxos", "guest@nyxos.io", "Ana Perez",
        "Ana", "Perez", "+593987654321", true);
    OtpChallenge challenge = new OtpChallenge(
        UUID.randomUUID(), "+593987654321", "WHATSAPP", "PASSWORD_RESET",
        sha256("654321"), Instant.now().plusSeconds(300));

    when(userRepository.findByEmail("guest@nyxos.io")).thenReturn(Optional.of(profile));
    when(otpRepository.findTopByTargetAndPurposeOrderByCreatedAtDesc("+593987654321", "PASSWORD_RESET"))
        .thenReturn(Optional.of(challenge));

    service.resetPassword("guest@nyxos.io", "WHATSAPP", "654321", "NewSecurePass2026!");

    verify(directoryGateway).updatePassword("guest@nyxos.io", "NewSecurePass2026!");
    assertNotNull(challenge.getConsumedAt());
  }

  @Test
  void registerVerified_rejectsWrongOtpCode() {
    String email = "user@nyxos.io";
    OtpChallenge validChallenge = new OtpChallenge(
        UUID.randomUUID(), email, "EMAIL", "REGISTER", sha256("111111"), Instant.now().plusSeconds(300));

    when(userRepository.existsByEmail(email)).thenReturn(false);
    when(otpRepository.findTopByTargetAndPurposeOrderByCreatedAtDesc(email, "REGISTER"))
        .thenReturn(Optional.of(validChallenge));

    assertThrows(IllegalArgumentException.class, () ->
        service.registerVerified(email, "Luis", "Vega", "+593990000000", "Pass123456!", "999999"));
    verifyNoInteractions(directoryGateway);
  }

  private String sha256(String input) {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      return HexFormat.of().formatHex(digest.digest(input.getBytes(StandardCharsets.UTF_8)));
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }
}