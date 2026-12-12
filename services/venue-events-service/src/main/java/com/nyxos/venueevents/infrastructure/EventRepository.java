package com.nyxos.venueevents.infrastructure;

import com.nyxos.venueevents.domain.EventEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EventRepository extends JpaRepository<EventEntity, UUID> {
  List<EventEntity> findByStatus(EventEntity.Status status);
}