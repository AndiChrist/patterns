package io.github.andichrist.microservices.cqrs;

import io.github.andichrist.microservices.cqrs.OrderCommand.AddItem;
import io.github.andichrist.microservices.cqrs.OrderCommand.PlaceOrder;
import io.github.andichrist.microservices.cqrs.OrderCommand.ShipOrder;
import io.github.andichrist.microservices.eventSourcing.EventStore;
import io.github.andichrist.microservices.eventSourcing.Order;
import io.github.andichrist.microservices.eventSourcing.OrderEvent;

import java.util.List;
import java.util.function.Function;

/**
 * Die Schreibseite (Command Side).
 *
 * <p>Ablauf je Befehl: Geschichte laden, Aggregat rekonstruieren, Aggregat entscheiden
 * lassen, Events mit der gelesenen Version anhängen. Die Schreibseite kennt keine
 * Lesemodelle und bietet keine Abfragen an — ihr einziges Ergebnis sind Events.
 */
public class OrderCommandHandler {

  private final EventStore<OrderEvent> store;

  public OrderCommandHandler(EventStore<OrderEvent> store) {
    this.store = store;
  }

  public void handle(OrderCommand command) {
    switch (command) {
      case PlaceOrder c -> {
        if (!store.load(c.orderId()).isEmpty()) {
          throw new IllegalStateException("Bestellung " + c.orderId() + " existiert bereits");
        }
        store.append(c.orderId(), 0, Order.place(c.orderId(), c.customer()));
      }
      case AddItem c -> execute(c.orderId(), order -> order.addItem(c.product(), c.quantity(), c.unitPrice()));
      case ShipOrder c -> execute(c.orderId(), Order::ship);
    }
  }

  private void execute(String orderId, Function<Order, List<OrderEvent>> decision) {
    List<OrderEvent> history = store.load(orderId);
    if (history.isEmpty()) {
      throw new IllegalArgumentException("Unbekannte Bestellung " + orderId);
    }
    Order order = Order.replay(history);
    store.append(orderId, order.version(), decision.apply(order));
  }
}
