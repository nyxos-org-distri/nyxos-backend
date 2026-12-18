package com.nyxos.accesscontrol.infrastructure;

import com.nyxos.accesscontrol.domain.ScanDecision;
import com.nyxos.accesscontrol.domain.TicketReplica;
import com.nyxos.accesscontrol.domain.TicketReplicaStore;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import org.springframework.stereotype.Repository;

@Repository
public class InMemoryTicketReplicaStore implements TicketReplicaStore {
  private final ConcurrentHashMap<String, TicketReplica> replicas = new ConcurrentHashMap<>();
  private final Deque<ScanDecision> logs = new ConcurrentLinkedDeque<>();

  @Override
  public void upsert(TicketReplica replica) {
    replicas.put(replica.ticketId(), replica);
  }

  @Override
  public Optional<TicketReplica> findByTicketId(String ticketId) {
    return Optional.ofNullable(replicas.get(ticketId));
  }

  @Override
  public void recordScan(ScanDecision decision) {
    logs.addFirst(decision);
    while (logs.size() > 100) {
      logs.removeLast();
    }
  }

  @Override
  public List<ScanDecision> recentScans() {
    return new ArrayList<>(logs);
  }

  @Override
  public long countByStatus(String status) {
    return replicas.values().stream().filter(t -> status.equals(t.status())).count();
  }

  @Override
  public long totalCount() {
    return replicas.size();
  }
}