package com.nyxos.ticketing.domain;

import java.util.UUID;

public interface PaymentGateway {
  boolean charge(UUID orderId, UUID userId, long amountCents, String currency);
}