package com.nyxos.accesscontrol.domain;

import java.time.Instant;

public record ScanDecision(
    String scanId,
    String ticketId,
    String eventId,
    String gateId,
    String decision,
    String reason,
    Instant scannedAt) {}