package com.nyxos.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nyxos.identity.application.AuthService;
import com.nyxos.identity.domain.*;
import com.nyxos.identity.domain.IdentityExceptions.InvalidCredentialsException;
import com.nyxos.identity.infrastructure.*;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
  @Mock private DirectoryGateway directoryGateway;
  @Mock private UserProfileRepository userRepository;
  @Mock private RoleAssignmentRepository roleRepository;
  @Mock private RefreshTokenRepository refreshTokenRepository;
  @Mock private LoginAttemptRepository loginAttemptRepository;
  @Mock private OutboxEventRepository outboxRepository;

  private JwtTokenProvider jwtProvider;
  private AuthService authService;

  @BeforeEach
  void setUp() {
    jwtProvider = new JwtTokenProvider("https://auth.nyxos.local", 900);
    authService = new AuthService(
        directoryGateway, userRepository, roleRepository,
        refreshTokenRepository, loginAttemptRepository, outboxRepository,
        jwtProvider, new ObjectMapper(), 604800, 5, 15);
  }

  @Test
  void registerShouldCreateAdUserProfileAndOutboxEvent() {
    when(userRepository.existsByEmail("guest@nyxos.io")).thenReturn(false);
    when(directoryGateway.createUser("guest@nyxos.io", "Guest User", "StrongPass123!"))
        .thenReturn(new DirectoryGateway.DirectoryUser("CN=guestnyxosio,CN=Users,DC=corp,DC=nyxos,DC=local", "guest@nyxos.io", List.of("NyxOS-Guests")));
    when(userRepository.save(any(UserProfile.class))).thenAnswer(inv -> inv.getArgument(0));

    AuthService.UserView view = authService.register("guest@nyxos.io", "Guest User", "StrongPass123!");

    assertThat(view.email()).isEqualTo("guest@nyxos.io");
    assertThat(view.roles()).containsExactly("GUEST");

    ArgumentCaptor<OutboxEvent> outboxCaptor = ArgumentCaptor.forClass(OutboxEvent.class);
    verify(outboxRepository).save(outboxCaptor.capture());
    assertThat(outboxCaptor.getValue().getTopic()).isEqualTo(AuthService.TOPIC_USER_REGISTERED);
  }

  @Test
  void loginShouldIssueValidRs256JwtAndExposeJwks() {
    UUID userId = UUID.randomUUID();
    UserProfile profile = new UserProfile(userId, "CN=guest,DC=corp,DC=nyxos,DC=local", "guest@nyxos.io", "Guest");
    when(userRepository.findByEmail("guest@nyxos.io")).thenReturn(Optional.of(profile));
    when(directoryGateway.authenticate("guest@nyxos.io", "StrongPass123!"))
        .thenReturn(new DirectoryGateway.DirectoryUser(profile.getDirectoryDn(), "guest@nyxos.io", List.of("NyxOS-Guests")));
    when(roleRepository.findByUserId(userId)).thenReturn(List.of(new RoleAssignment(userId, "GUEST", "SYSTEM")));

    AuthService.AuthTokens tokens = authService.login("guest@nyxos.io", "StrongPass123!", "127.0.0.1");

    JwtTokenProvider.TokenPrincipal principal = jwtProvider.validateToken(tokens.accessToken());
    assertThat(principal.userId()).isEqualTo(userId);
    assertThat(principal.roles()).containsExactly("GUEST");
    assertThat(jwtProvider.getJwks()).containsKey("keys");
  }

  @Test
  void repeatedFailedLoginShouldWriteLockoutOutboxEvent() {
    when(userRepository.findByEmail("guest@nyxos.io")).thenReturn(Optional.empty());
    when(directoryGateway.authenticate("guest@nyxos.io", "wrong")).thenThrow(new InvalidCredentialsException("bad"));
    when(loginAttemptRepository.countByUsernameAndSucceededFalseAndOccurredAtAfter(any(), any())).thenReturn(5L);

    assertThatThrownBy(() -> authService.login("guest@nyxos.io", "wrong", "10.0.0.1"))
        .isInstanceOf(InvalidCredentialsException.class);

    ArgumentCaptor<OutboxEvent> outboxCaptor = ArgumentCaptor.forClass(OutboxEvent.class);
    verify(outboxRepository).save(outboxCaptor.capture());
    assertThat(outboxCaptor.getValue().getTopic()).isEqualTo(AuthService.TOPIC_LOGIN_FAILED);
  }
}