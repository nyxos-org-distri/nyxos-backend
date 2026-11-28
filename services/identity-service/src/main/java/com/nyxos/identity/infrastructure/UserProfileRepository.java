package com.nyxos.identity.infrastructure;

import com.nyxos.identity.domain.UserProfile;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserProfileRepository extends JpaRepository<UserProfile, UUID> {
  Optional<UserProfile> findByEmail(String email);
  boolean existsByEmail(String email);
}