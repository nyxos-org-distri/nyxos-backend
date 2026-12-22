package com.nyxos.occupancy.domain;

/**
 * Domain port for publishing occupancy domain events to Kafka.
 */
public interface OccupancyEventPublisher {

  void publishUpdated(OccupancySnapshot snapshot);

  void publishThresholdReached(String eventId, int threshold, long currentCount, double percentage);
}