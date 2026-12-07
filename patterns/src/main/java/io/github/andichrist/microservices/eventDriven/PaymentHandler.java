package io.github.andichrist.microservices.eventDriven;

import io.github.andichrist.microservices.eventDriven.ShopEvent.OrderDetails;
import io.github.andichrist.microservices.eventDriven.ShopEvent.PaymentCompleted;
import io.github.andichrist.microservices.eventDriven.ShopEvent.PaymentFailed;
import io.github.andichrist.microservices.eventDriven.ShopEvent.ShipmentScheduled;
import io.github.andichrist.microservices.saga.order.PaymentService;

/** Zahlungsdienst: belastet auf {@code ShipmentScheduled} — der letzte Schritt, der scheitern kann. */
public class PaymentHandler {

  public PaymentHandler(EventBus<ShopEvent> bus, PaymentService payments) {
    bus.subscribe(ShipmentScheduled.class, e -> {
      OrderDetails order = e.order();
      try {
        payments.charge(order.orderId(), order.customer(), order.amount());
        bus.publish(new PaymentCompleted(order));
      } catch (IllegalStateException ex) {
        bus.publish(new PaymentFailed(order, ex.getMessage()));
      }
    });
  }
}
