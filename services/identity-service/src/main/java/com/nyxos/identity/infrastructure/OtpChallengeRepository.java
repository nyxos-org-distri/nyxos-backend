package com.nyxos.identity.infrastructure;

import com.nyxos.identity.domain.OtpChallenge;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OtpChallengeRepository extends JpaRepository<OtpChallenge, UUID> {
  Optional<OtpChallenge> findTopByTargetAndPurposeOrderByCreatedAtDesc(String target, String purpose);
}