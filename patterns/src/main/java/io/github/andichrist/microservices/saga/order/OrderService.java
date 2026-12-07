package io.github.andichrist.microservices.saga.order;

import java.util.HashMap;
import java.util.Map;

/**
 * Bestelldienst. Eine neue Bestellung ist zunächst PENDING — ein "semantischer Lock":
 * Sie ist sichtbar, aber erkennbar noch nicht gültig. Erst der letzte Saga-Schritt gibt
 * sie frei (APPROVED), der Ausgleich lehnt sie ab (REJECTED).
 *
 * <p>Das ersetzt die Isolation, die eine Saga im Gegensatz zu einer ACID-Transaktion nicht
 * hat: Andere sehen Zwischenzustände, aber sie sehen auch, dass es Zwischenzustände sind.
 */
public class OrderService {

  public enum Status { PENDING, APPROVED, REJECTED }

  private final Map<String, Status> orders = new HashMap<>();

  public void create(String orderId) {
    if (orders.putIfAbsent(orderId, Status.PENDING) != null) {
      throw new IllegalStateException("Bestellung " + orderId + " existiert bereits");
    }
  }

  public void approve(String orderId) {
    orders.replace(orderId, Status.PENDING, Status.APPROVED);
  }

  public void reject(String orderId) {
    orders.replace(orderId, Status.PENDING, Status.REJECTED);
  }

  public Status status(String orderId) {
    return orders.get(orderId);
  }
}
