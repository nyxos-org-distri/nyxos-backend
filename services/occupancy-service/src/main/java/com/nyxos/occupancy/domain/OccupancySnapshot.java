package com.nyxos.occupancy.domain;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public record OccupancySnapshot(
    String eventId,
    long currentCount,
    int maxCapacity,
    double percentage,
    String status,
    Map<String, Long> zones,
    List<Integer> thresholds,
    Instant updatedAt) {

  public static String deriveStatus(double percentage) {
    if (percentage >= 100.0) {
      return "FULL";
    }
    if (percentage >= 95.0) {
      return "CRITICAL";
    }
    if (percentage >= 80.0) {
      return "WARNING";
    }
    return "NORMAL";
  }
}