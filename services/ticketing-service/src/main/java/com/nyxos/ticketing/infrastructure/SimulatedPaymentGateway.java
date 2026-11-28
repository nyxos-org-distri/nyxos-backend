package com.nyxos.ticketing.infrastructure;

import com.nyxos.ticketing.domain.PaymentGateway;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class SimulatedPaymentGateway implements PaymentGateway {
  private static final Logger log = LoggerFactory.getLogger(SimulatedPaymentGateway.class);
  private final String mode;

  public SimulatedPaymentGateway(@Value("${nyxos.payment.mode:simulated}") String mode) {
    this.mode = mode;
    log.info("Ticketing PaymentGateway initialized in mode: {}", mode);
  }

  @Override
  public boolean charge(UUID orderId, UUID userId, long amountCents, String currency) {
    log.info("[PAYMENT-MODE={}] Charging order {} for user {} amount {} {}", mode, orderId, userId, amountCents, currency);
    return amountCents > 0;
  }
}