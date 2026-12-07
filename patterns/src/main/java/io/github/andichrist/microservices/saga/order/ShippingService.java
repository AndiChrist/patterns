package io.github.andichrist.microservices.saga.order;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** Versanddienst: plant eine Lieferung, sofern das Zielland beliefert wird. */
public class ShippingService {

  private final Set<String> supportedCountries;
  private final Map<String, String> shipments = new HashMap<>();

  public ShippingService(Set<String> supportedCountries) {
    this.supportedCountries = Set.copyOf(supportedCountries);
  }

  public void schedule(String orderId, String country) {
    if (!supportedCountries.contains(country)) {
      throw new IllegalStateException("Kein Versand nach " + country);
    }
    shipments.put(orderId, country);
  }

  /** Idempotent: eine zweite Stornierung derselben Lieferung ändert nichts. */
  public void cancel(String orderId) {
    shipments.remove(orderId);
  }

  public boolean isScheduled(String orderId) {
    return shipments.containsKey(orderId);
  }
}
