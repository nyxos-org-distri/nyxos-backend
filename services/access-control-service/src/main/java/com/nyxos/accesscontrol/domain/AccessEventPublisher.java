package com.nyxos.accesscontrol.domain;

public interface AccessEventPublisher {
  void publishDecision(ScanDecision decision);
}