package io.github.andichrist.microservices.eventDriven;

import io.github.andichrist.microservices.eventDriven.ShopEvent.OrderApproved;
import io.github.andichrist.microservices.eventDriven.ShopEvent.OrderDetails;
import io.github.andichrist.microservices.eventDriven.ShopEvent.OrderPlaced;
import io.github.andichrist.microservices.eventDriven.ShopEvent.OrderRejected;
import io.github.andichrist.microservices.eventDriven.ShopEvent.PaymentCompleted;
import io.github.andichrist.microservices.eventDriven.ShopEvent.PaymentFailed;
import io.github.andichrist.microservices.eventDriven.ShopEvent.ShipmentRejected;
import io.github.andichrist.microservices.eventDriven.ShopEvent.StockUnavailable;
import io.github.andichrist.microservices.saga.order.OrderService;

/**
 * Bestelldienst: nimmt Bestellungen an, stößt die Kette mit {@code OrderPlaced} an und
 * schließt sie ab, sobald Zahlung oder ein Fehler gemeldet wird.
 *
 * <p>Er ruft keinen anderen Dienst auf und weiß nicht, wer auf {@code OrderPlaced} reagiert.
 */
public class OrderHandler {

  private final EventBus<ShopEvent> bus;
  private final OrderService orders;

  public OrderHandler(EventBus<ShopEvent> bus, OrderService orders) {
    this.bus = bus;
    this.orders = orders;

    bus.subscribe(PaymentCompleted.class, e -> approve(e.order()));
    bus.subscribe(StockUnavailable.class, e -> reject(e.order(), e.reason()));
    bus.subscribe(ShipmentRejected.class, e -> reject(e.order(), e.reason()));
    bus.subscribe(PaymentFailed.class, e -> reject(e.order(), e.reason()));
  }

  /**
   * Der einzige Befehl im System. Er antwortet sofort — die Bestellung ist danach PENDING,
   * das Ergebnis steht erst fest, wenn alle Events verarbeitet sind.
   */
  public void place(OrderDetails order) {
    orders.create(order.orderId());
    bus.publish(new OrderPlaced(order));
  }

  private void approve(OrderDetails order) {
    orders.approve(order.orderId());
    bus.publish(new OrderApproved(order));
  }

  private void reject(OrderDetails order, String reason) {
    orders.reject(order.orderId());
    bus.publish(new OrderRejected(order, reason));
  }
}
