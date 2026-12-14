package com.nyxos.accesscontrol.domain;

import java.util.List;
import java.util.Optional;

public interface TicketReplicaStore {
  void upsert(TicketReplica replica);
  Optional<TicketReplica> findByTicketId(String ticketId);
  void recordScan(ScanDecision decision);
  List<ScanDecision> recentScans();
  long countByStatus(String status);
  long totalCount();
}