package com.nyxos.occupancy.domain;

import java.util.List;

/**
 * Domain port for real-time atomic occupancy state (implemented by Redis).
 */
public interface OccupancyStore {

  void initializeEvent(String eventId, int maxCapacity, List<Integer> thresholds);

  /**
   * Atomically increments occupancy if entryId has not been seen before.
   * Returns -1 when entryId is a duplicate.
   */
  long recordEntry(String eventId, String entryId, String zone);

  /**
   * Atomically decrements occupancy (floored at 0) if exitId has not been seen before.
   * Returns -1 when exitId is a duplicate.
   */
  long recordExit(String eventId, String exitId, String zone);

  OccupancySnapshot getSnapshot(String eventId);

  void updateThresholds(String eventId, List<Integer> thresholds);

  /**
   * Marks a threshold (e.g. 80, 95, 100) as alerted once per event.
   * Returns true only on the first crossing.
   */
  boolean markThresholdAlerted(String eventId, int threshold);
}