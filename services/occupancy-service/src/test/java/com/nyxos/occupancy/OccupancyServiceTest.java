package com.nyxos.occupancy;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.nyxos.occupancy.application.OccupancyService;
import com.nyxos.occupancy.domain.OccupancyEventPublisher;
import com.nyxos.occupancy.domain.OccupancySnapshot;
import com.nyxos.occupancy.domain.OccupancyStore;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class OccupancyServiceTest {

  @Test
  void registerEntry_publishesUpdatedAndThresholdOnceWhenCrossing80Percent() {
    OccupancyStore store = mock(OccupancyStore.class);
    OccupancyEventPublisher publisher = mock(OccupancyEventPublisher.class);
    OccupancyService service = new OccupancyService(store, publisher);

    OccupancySnapshot snapshot = new OccupancySnapshot(
        "evt-1", 80, 100, 80.0, "WARNING", Map.of("VIP", 80L), List.of(80, 95, 100), Instant.now());

    when(store.recordEntry("evt-1", "entry-80", "VIP")).thenReturn(80L);
    when(store.getSnapshot("evt-1")).thenReturn(snapshot);
    when(store.markThresholdAlerted("evt-1", 80)).thenReturn(true);

    OccupancySnapshot result = service.registerEntry("evt-1", "entry-80", "vip");

    assertEquals(80, result.currentCount());
    verify(publisher).publishThresholdReached("evt-1", 80, 80L, 80.0);
    verify(publisher).publishUpdated(snapshot);
  }

  @Test
  void registerEntry_ignoresDuplicateEventAndDoesNotPublish() {
    OccupancyStore store = mock(OccupancyStore.class);
    OccupancyEventPublisher publisher = mock(OccupancyEventPublisher.class);
    OccupancyService service = new OccupancyService(store, publisher);

    OccupancySnapshot snapshot = new OccupancySnapshot(
        "evt-1", 10, 100, 10.0, "NORMAL", Map.of("MAIN", 10L), List.of(80, 95, 100), Instant.now());

    when(store.recordEntry("evt-1", "dup-1", "MAIN")).thenReturn(-1L);
    when(store.getSnapshot("evt-1")).thenReturn(snapshot);

    service.registerEntry("evt-1", "dup-1", "MAIN");

    verifyNoInteractions(publisher);
  }

  @Test
  void updateThresholds_rejectsOutOfRangeValues() {
    OccupancyStore store = mock(OccupancyStore.class);
    OccupancyEventPublisher publisher = mock(OccupancyEventPublisher.class);
    OccupancyService service = new OccupancyService(store, publisher);

    assertThrows(IllegalArgumentException.class, () -> service.updateThresholds("evt-1", List.of(150)));
    verifyNoInteractions(store);
  }
}