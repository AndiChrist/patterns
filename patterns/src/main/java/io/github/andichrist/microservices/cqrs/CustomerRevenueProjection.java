package io.github.andichrist.microservices.cqrs;

import io.github.andichrist.microservices.eventSourcing.OrderEvent;
import io.github.andichrist.microservices.eventSourcing.OrderEvent.ItemAdded;
import io.github.andichrist.microservices.eventSourcing.OrderEvent.OrderPlaced;
import io.github.andichrist.microservices.eventSourcing.OrderEvent.OrderShipped;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Lesemodell 2: Umsatz je Kunde, gezählt erst beim Versand — z. B. für das Controlling.
 *
 * <p>Gespeist aus denselben Events wie {@link OrderSummaryProjection}, aber ganz anders
 * geschnitten. Genau das ist der Punkt von CQRS: Jede Leseanforderung bekommt ihr eigenes,
 * passend zugeschnittenes Modell, ohne das Schreibmodell zu verbiegen. Ein neues Lesemodell
 * lässt sich jederzeit nachrüsten, indem man alle bisherigen Events hineinspielt.
 */
public class CustomerRevenueProjection implements Consumer<OrderEvent> {

  private final Map<String, String> customerByOrder = new HashMap<>();
  private final Map<String, BigDecimal> pendingByOrder = new HashMap<>();
  private final Map<String, BigDecimal> revenueByCustomer = new HashMap<>();

  @Override
  public void accept(OrderEvent event) {
    switch (event) {
      case OrderPlaced e -> {
        customerByOrder.put(e.orderId(), e.customer());
        pendingByOrder.put(e.orderId(), BigDecimal.ZERO);
      }
      case ItemAdded e -> pendingByOrder.merge(e.orderId(),
          e.unitPrice().multiply(BigDecimal.valueOf(e.quantity())), BigDecimal::add);
      case OrderShipped e -> revenueByCustomer.merge(customerByOrder.get(e.orderId()),
          pendingByOrder.remove(e.orderId()), BigDecimal::add);
    }
  }

  public BigDecimal revenueOf(String customer) {
    return revenueByCustomer.getOrDefault(customer, BigDecimal.ZERO);
  }
}
