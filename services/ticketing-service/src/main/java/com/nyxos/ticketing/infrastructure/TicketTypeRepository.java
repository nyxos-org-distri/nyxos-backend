package com.nyxos.ticketing.infrastructure;

import com.nyxos.ticketing.domain.TicketType;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TicketTypeRepository extends JpaRepository<TicketType, UUID> {
  List<TicketType> findByEventId(String eventId);
}