package io.github.andichrist.microservices.eventDriven;

import io.github.andichrist.microservices.eventDriven.ShopEvent.OrderDetails;
import io.github.andichrist.microservices.eventDriven.ShopEvent.OrderPlaced;
import io.github.andichrist.microservices.eventDriven.ShopEvent.PaymentFailed;
import io.github.andichrist.microservices.eventDriven.ShopEvent.ShipmentRejected;
import io.github.andichrist.microservices.eventDriven.ShopEvent.StockReserved;
import io.github.andichrist.microservices.eventDriven.ShopEvent.StockUnavailable;
import io.github.andichrist.microservices.saga.order.InventoryService;

/**
 * Lagerdienst: reserviert auf {@code OrderPlaced} und gibt frei, wenn ein späterer Schritt
 * scheitert.
 *
 * <p>Hier zeigt sich der Preis der Choreografie: Der Lagerdienst muss selbst wissen, nach
 * welchen fremden Fehlern er ausgleichen muss. Kommt ein neuer Schritt mit eigenem
 * Fehler-Event hinzu, muss auch er angepasst werden.
 */
public class InventoryHandler {

  public InventoryHandler(EventBus<ShopEvent> bus, InventoryService inventory) {
    bus.subscribe(OrderPlaced.class, e -> {
      OrderDetails order = e.order();
      try {
        inventory.reserve(order.orderId(), order.product(), order.quantity());
        bus.publish(new StockReserved(order));
      } catch (IllegalStateException ex) {
        bus.publish(new StockUnavailable(order, ex.getMessage()));
      }
    });

    bus.subscribe(ShipmentRejected.class, e -> inventory.release(e.order().orderId()));
    bus.subscribe(PaymentFailed.class, e -> inventory.release(e.order().orderId()));
  }
}
