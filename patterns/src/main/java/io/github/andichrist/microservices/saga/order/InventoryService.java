package io.github.andichrist.microservices.saga.order;

import java.util.HashMap;
import java.util.Map;

/** Lagerdienst: reserviert Ware je Bestellung und gibt sie beim Ausgleich wieder frei. */
public class InventoryService {

  private record Reservation(String product, int quantity) { }

  private final Map<String, Integer> stock = new HashMap<>();
  private final Map<String, Reservation> reservations = new HashMap<>();

  public void addStock(String product, int quantity) {
    stock.merge(product, quantity, Integer::sum);
  }

  public void reserve(String orderId, String product, int quantity) {
    int available = available(product);
    if (available < quantity) {
      throw new IllegalStateException(
          "Nur %d × %s auf Lager, %d angefragt".formatted(available, product, quantity));
    }
    stock.put(product, available - quantity);
    reservations.put(orderId, new Reservation(product, quantity));
  }

  /** Idempotent: eine zweite Freigabe derselben Bestellung ändert nichts. */
  public void release(String orderId) {
    Reservation reservation = reservations.remove(orderId);
    if (reservation != null) {
      addStock(reservation.product(), reservation.quantity());
    }
  }

  public int available(String product) {
    return stock.getOrDefault(product, 0);
  }

  public boolean isReserved(String orderId) {
    return reservations.containsKey(orderId);
  }
}
