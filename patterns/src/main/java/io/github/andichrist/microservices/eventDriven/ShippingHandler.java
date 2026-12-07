package io.github.andichrist.microservices.eventDriven;

import io.github.andichrist.microservices.eventDriven.ShopEvent.OrderDetails;
import io.github.andichrist.microservices.eventDriven.ShopEvent.PaymentFailed;
import io.github.andichrist.microservices.eventDriven.ShopEvent.ShipmentRejected;
import io.github.andichrist.microservices.eventDriven.ShopEvent.ShipmentScheduled;
import io.github.andichrist.microservices.eventDriven.ShopEvent.StockReserved;
import io.github.andichrist.microservices.saga.order.ShippingService;

/** Versanddienst: plant auf {@code StockReserved} und storniert, wenn die Zahlung scheitert. */
public class ShippingHandler {

  public ShippingHandler(EventBus<ShopEvent> bus, ShippingService shipping) {
    bus.subscribe(StockReserved.class, e -> {
      OrderDetails order = e.order();
      try {
        shipping.schedule(order.orderId(), order.country());
        bus.publish(new ShipmentScheduled(order));
      } catch (IllegalStateException ex) {
        bus.publish(new ShipmentRejected(order, ex.getMessage()));
      }
    });

    bus.subscribe(PaymentFailed.class, e -> shipping.cancel(e.order().orderId()));
  }
}
