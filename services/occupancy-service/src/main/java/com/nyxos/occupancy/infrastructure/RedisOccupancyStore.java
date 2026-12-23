package com.nyxos.occupancy.infrastructure;

import com.nyxos.occupancy.application.OccupancyService;
import com.nyxos.occupancy.domain.OccupancySnapshot;
import com.nyxos.occupancy.domain.OccupancyStore;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Repository;

@Repository
public class RedisOccupancyStore implements OccupancyStore {

  private static final DefaultRedisScript<Long> ENTRY_SCRIPT = new DefaultRedisScript<>(
      """
      if redis.call('SISMEMBER', KEYS[1], ARGV[1]) == 1 then
        return -1
      end
      redis.call('SADD', KEYS[1], ARGV[1])
      redis.call('EXPIRE', KEYS[1], tonumber(ARGV[3]))
      local total = redis.call('INCR', KEYS[2])
      redis.call('EXPIRE', KEYS[2], tonumber(ARGV[3]))
      redis.call('HINCRBY', KEYS[3], ARGV[2], 1)
      redis.call('EXPIRE', KEYS[3], tonumber(ARGV[3]))
      redis.call('HSET', KEYS[4], 'updatedAt', ARGV[4])
      redis.call('EXPIRE', KEYS[4], tonumber(ARGV[3]))
      return total
      """,
      Long.class);

  private static final DefaultRedisScript<Long> EXIT_SCRIPT = new DefaultRedisScript<>(
      """
      if redis.call('SISMEMBER', KEYS[1], ARGV[1]) == 1 then
        return -1
      end
      redis.call('SADD', KEYS[1], ARGV[1])
      redis.call('EXPIRE', KEYS[1], tonumber(ARGV[3]))
      local cur = tonumber(redis.call('GET', KEYS[2]) or '0')
      local total = cur > 0 and redis.call('DECR', KEYS[2]) or 0
      redis.call('EXPIRE', KEYS[2], tonumber(ARGV[3]))
      local zcur = tonumber(redis.call('HGET', KEYS[3], ARGV[2]) or '0')
      if zcur > 0 then
        redis.call('HINCRBY', KEYS[3], ARGV[2], -1)
      end
      redis.call('EXPIRE', KEYS[3], tonumber(ARGV[3]))
      redis.call('HSET', KEYS[4], 'updatedAt', ARGV[4])
      redis.call('EXPIRE', KEYS[4], tonumber(ARGV[3]))
      return total
      """,
      Long.class);

  private final StringRedisTemplate redis;
  private final int defaultCapacity;
  private final long ttlSeconds;

  public RedisOccupancyStore(
      StringRedisTemplate redis,
      @Value("${nyxos.occupancy.default-capacity:500}") int defaultCapacity,
      @Value("${nyxos.occupancy.ttl-hours:48}") long ttlHours) {
    this.redis = redis;
    this.defaultCapacity = defaultCapacity;
    this.ttlSeconds = Duration.ofHours(ttlHours).toSeconds();
  }

  @Override
  public void initializeEvent(String eventId, int maxCapacity, List<Integer> thresholds) {
    String metaKey = key(eventId, "meta");
    String csvThresholds = thresholds.stream().map(String::valueOf).collect(Collectors.joining(","));
    redis.opsForHash().putAll(metaKey, Map.of(
        "capacity", String.valueOf(maxCapacity),
        "thresholds", csvThresholds,
        "updatedAt", Instant.now().toString()));
    redis.expire(metaKey, Duration.ofSeconds(ttlSeconds));
  }

  @Override
  public long recordEntry(String eventId, String entryId, String zone) {
    Long result = redis.execute(
        ENTRY_SCRIPT,
        List.of(key(eventId, "seen"), key(eventId, "total"), key(eventId, "zones"), key(eventId, "meta")),
        entryId,
        zone,
        String.valueOf(ttlSeconds),
        Instant.now().toString());
    return result != null ? result : 0L;
  }

  @Override
  public long recordExit(String eventId, String exitId, String zone) {
    Long result = redis.execute(
        EXIT_SCRIPT,
        List.of(key(eventId, "seen"), key(eventId, "total"), key(eventId, "zones"), key(eventId, "meta")),
        exitId,
        zone,
        String.valueOf(ttlSeconds),
        Instant.now().toString());
    return result != null ? result : 0L;
  }

  @Override
  public OccupancySnapshot getSnapshot(String eventId) {
    String totalRaw = redis.opsForValue().get(key(eventId, "total"));
    long currentCount = totalRaw != null ? Long.parseLong(totalRaw) : 0L;

    Map<Object, Object> meta = redis.opsForHash().entries(key(eventId, "meta"));
    int capacity = meta.containsKey("capacity")
        ? Integer.parseInt(meta.get("capacity").toString())
        : defaultCapacity;
    List<Integer> thresholds = meta.containsKey("thresholds")
        ? parseThresholds(meta.get("thresholds").toString())
        : OccupancyService.DEFAULT_THRESHOLDS;
    Instant updatedAt = meta.containsKey("updatedAt")
        ? Instant.parse(meta.get("updatedAt").toString())
        : Instant.now();

    Map<Object, Object> rawZones = redis.opsForHash().entries(key(eventId, "zones"));
    Map<String, Long> zones = new LinkedHashMap<>();
    for (Map.Entry<Object, Object> entry : rawZones.entrySet()) {
      zones.put(entry.getKey().toString(), Long.parseLong(entry.getValue().toString()));
    }

    double percentage = capacity > 0 ? Math.round((currentCount * 10000.0) / capacity) / 100.0 : 0.0;
    return new OccupancySnapshot(
        eventId,
        currentCount,
        capacity,
        percentage,
        OccupancySnapshot.deriveStatus(percentage),
        zones,
        thresholds,
        updatedAt);
  }

  @Override
  public void updateThresholds(String eventId, List<Integer> thresholds) {
    String metaKey = key(eventId, "meta");
    String csvThresholds = thresholds.stream().map(String::valueOf).collect(Collectors.joining(","));
    redis.opsForHash().put(metaKey, "thresholds", csvThresholds);
    redis.opsForHash().put(metaKey, "updatedAt", Instant.now().toString());
    redis.expire(metaKey, Duration.ofSeconds(ttlSeconds));
  }

  @Override
  public boolean markThresholdAlerted(String eventId, int threshold) {
    String alertsKey = key(eventId, "alerts");
    Long added = redis.opsForSet().add(alertsKey, String.valueOf(threshold));
    redis.expire(alertsKey, Duration.ofSeconds(ttlSeconds));
    return added != null && added == 1L;
  }

  private String key(String eventId, String suffix) {
    return "occ:" + eventId + ":" + suffix;
  }

  private List<Integer> parseThresholds(String csv) {
    return Arrays.stream(csv.split(","))
        .map(String::trim)
        .filter(s -> !s.isEmpty())
        .map(Integer::parseInt)
        .toList();
  }
}