package com.nyxos.venueevents.infrastructure;

import com.nyxos.venueevents.domain.Venue;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VenueRepository extends JpaRepository<Venue, UUID> {}