package com.nyxos.identity.infrastructure;

import com.nyxos.identity.domain.LoginAttempt;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LoginAttemptRepository extends JpaRepository<LoginAttempt, UUID> {
  long countByUsernameAndSucceededFalseAndOccurredAtAfter(String username, Instant since);
}