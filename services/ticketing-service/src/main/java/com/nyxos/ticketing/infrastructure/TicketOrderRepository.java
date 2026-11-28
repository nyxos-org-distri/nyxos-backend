package com.nyxos.ticketing.infrastructure;

import com.nyxos.ticketing.domain.TicketOrder;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TicketOrderRepository extends JpaRepository<TicketOrder, UUID> {
  Optional<TicketOrder> findByIdempotencyKey(String idempotencyKey);
}