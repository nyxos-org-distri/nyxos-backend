package com.nyxos.occupancy.application;

import com.nyxos.occupancy.domain.OccupancyEventPublisher;
import com.nyxos.occupancy.domain.OccupancySnapshot;
import com.nyxos.occupancy.domain.OccupancyStore;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class OccupancyService {
  public static final List<Integer> DEFAULT_THRESHOLDS = List.of(80, 95, 100);

  private final OccupancyStore store;
  private final OccupancyEventPublisher publisher;

  public OccupancyService(OccupancyStore store, OccupancyEventPublisher publisher) {
    this.store = store;
    this.publisher = publisher;
  }

  public void initializeEvent(String eventId, int maxCapacity) {
    if (maxCapacity <= 0) {
      throw new IllegalArgumentException("Max capacity must be positive");
    }
    store.initializeEvent(eventId, maxCapacity, DEFAULT_THRESHOLDS);
  }

  public OccupancySnapshot registerEntry(String eventId, String entryId, String zone) {
    String effectiveZone = (zone == null || zone.isBlank()) ? "MAIN" : zone.trim().toUpperCase();
    long updatedTotal = store.recordEntry(eventId, entryId, effectiveZone);
    OccupancySnapshot snapshot = store.getSnapshot(eventId);
    if (updatedTotal < 0) {
      // Duplicate Kafka delivery ignored by idempotency set
      return snapshot;
    }

    evaluateThresholds(snapshot);
    publisher.publishUpdated(snapshot);
    return snapshot;
  }

  public OccupancySnapshot registerExit(String eventId, String exitId, String zone) {
    String effectiveZone = (zone == null || zone.isBlank()) ? "MAIN" : zone.trim().toUpperCase();
    long updatedTotal = store.recordExit(eventId, exitId, effectiveZone);
    OccupancySnapshot snapshot = store.getSnapshot(eventId);
    if (updatedTotal < 0) {
      return snapshot;
    }

    publisher.publishUpdated(snapshot);
    return snapshot;
  }

  public OccupancySnapshot getSnapshot(String eventId) {
    return store.getSnapshot(eventId);
  }

  public OccupancySnapshot updateThresholds(String eventId, List<Integer> thresholds) {
    if (thresholds == null || thresholds.isEmpty()) {
      throw new IllegalArgumentException("At least one threshold is required");
    }
    List<Integer> sanitized = thresholds.stream()
        .peek(t -> {
          if (t < 1 || t > 100) {
            throw new IllegalArgumentException("Thresholds must be between 1 and 100");
          }
        })
        .distinct()
        .sorted()
        .toList();
    store.updateThresholds(eventId, sanitized);
    return store.getSnapshot(eventId);
  }

  private void evaluateThresholds(OccupancySnapshot snapshot) {
    for (int threshold : snapshot.thresholds()) {
      if (snapshot.percentage() >= threshold
          && store.markThresholdAlerted(snapshot.eventId(), threshold)) {
        publisher.publishThresholdReached(
            snapshot.eventId(), threshold, snapshot.currentCount(), snapshot.percentage());
      }
    }
  }
}