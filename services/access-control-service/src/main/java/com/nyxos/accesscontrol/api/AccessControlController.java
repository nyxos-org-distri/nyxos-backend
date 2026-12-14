package com.nyxos.accesscontrol.api;

import com.nyxos.accesscontrol.application.AccessControlService;
import com.nyxos.accesscontrol.domain.ScanDecision;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/access")
public class AccessControlController {
  private final AccessControlService service;

  public AccessControlController(AccessControlService service) {
    this.service = service;
  }

  public record ScanRequest(String ticketId, String qrPayload, String gateId) {}

  @PostMapping("/scan")
  public ScanDecision scan(@RequestBody ScanRequest req) {
    return service.scan(req.ticketId(), req.qrPayload(), req.gateId());
  }

  @GetMapping("/logs")
  public List<ScanDecision> logs() {
    return service.recentScans();
  }

  @GetMapping("/replica/stats")
  public Map<String, Long> stats() {
    return service.stats();
  }
}