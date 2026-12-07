package io.github.andichrist.microservices.cqrs;

import io.github.andichrist.microservices.eventSourcing.OrderEvent;
import io.github.andichrist.microservices.eventSourcing.OrderEvent.ItemAdded;
import io.github.andichrist.microservices.eventSourcing.OrderEvent.OrderPlaced;
import io.github.andichrist.microservices.eventSourcing.OrderEvent.OrderShipped;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Lesemodell 1: eine fertige Übersichtszeile je Bestellung, z. B. für eine Bestellliste.
 *
 * <p>Eine Projektion übersetzt Events in eine Form, die genau für ihre Abfragen gebaut ist
 * — hier mit bereits ausgerechneter Summe. Die Abfrage rechnet nichts mehr, sie liest nur.
 * In einer echten Anwendung läge dahinter eine eigene Tabelle oder ein Suchindex.
 */
public class OrderSummaryProjection implements Consumer<OrderEvent> {

  /** Die Zeile, so wie die Oberfläche sie anzeigt. */
  public record OrderSummary(String orderId, String customer, int quantity, BigDecimal total,
                             boolean shipped) { }

  private final Map<String, OrderSummary> summaries = new LinkedHashMap<>();

  @Override
  public void accept(OrderEvent event) {
    switch (event) {
      case OrderPlaced e -> summaries.put(e.orderId(),
          new OrderSummary(e.orderId(), e.customer(), 0, BigDecimal.ZERO, false));
      case ItemAdded e -> summaries.computeIfPresent(e.orderId(), (_, s) -> new OrderSummary(
          s.orderId(), s.customer(), s.quantity() + e.quantity(),
          s.total().add(e.unitPrice().multiply(BigDecimal.valueOf(e.quantity()))), s.shipped()));
      case OrderShipped e -> summaries.computeIfPresent(e.orderId(), (_, s) -> new OrderSummary(
          s.orderId(), s.customer(), s.quantity(), s.total(), true));
    }
  }

  public Optional<OrderSummary> findById(String orderId) {
    return Optional.ofNullable(summaries.get(orderId));
  }

  public List<OrderSummary> openOrders() {
    return summaries.values().stream().filter(s -> !s.shipped()).toList();
  }
}
