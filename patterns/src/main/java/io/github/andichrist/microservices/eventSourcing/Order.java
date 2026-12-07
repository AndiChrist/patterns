package io.github.andichrist.microservices.eventSourcing;

import io.github.andichrist.microservices.eventSourcing.OrderEvent.ItemAdded;
import io.github.andichrist.microservices.eventSourcing.OrderEvent.OrderPlaced;
import io.github.andichrist.microservices.eventSourcing.OrderEvent.OrderShipped;

import java.math.BigDecimal;
import java.util.List;

/**
 * Das Bestellungs-Aggregat — sein Zustand existiert nur als Ergebnis seiner Events.
 *
 * <p>Zwei Arten von Methoden, streng getrennt:
 *
 * <ul>
 *   <li><b>Entscheiden</b> ({@link #place}, {@link #addItem}, {@link #ship}): prüft die
 *       Geschäftsregeln gegen den aktuellen Zustand und liefert die neuen Events. Verändert
 *       nichts — gespeichert wird erst, wenn der Event Store sie angenommen hat.
 *   <li><b>Anwenden</b> ({@link #apply}): führt ein Event in den Zustand nach. Prüft nichts,
 *       denn was geschehen ist, ist geschehen. Wird beim Wiederaufbau ({@link #replay})
 *       für jedes Event der Geschichte aufgerufen.
 * </ul>
 *
 * <p>Das Aggregat hält nur, was es für seine Entscheidungen braucht — Status und
 * Positionsanzahl. Summen, Kundenlisten und Ähnliches sind Sache der Lesemodelle.
 */
public final class Order {

  public enum Status { PLACED, SHIPPED }

  private String id;
  private Status status;
  private int itemCount;
  private long version;

  private Order() { }

  /** Stellt die Bestellung aus ihrer Geschichte wieder her. */
  public static Order replay(List<? extends OrderEvent> history) {
    if (history.isEmpty()) {
      throw new IllegalArgumentException("Eine Bestellung ohne Events existiert nicht");
    }
    var order = new Order();
    history.forEach(order::apply);
    return order;
  }

  /** Entscheidung für eine neue Bestellung — braucht keinen vorherigen Zustand. */
  public static List<OrderEvent> place(String orderId, String customer) {
    return List.of(new OrderPlaced(orderId, customer));
  }

  public List<OrderEvent> addItem(String product, int quantity, BigDecimal unitPrice) {
    if (status == Status.SHIPPED) {
      throw new IllegalStateException("Versandte Bestellung kann nicht mehr geändert werden");
    }
    if (quantity < 1) {
      throw new IllegalArgumentException("Menge muss mindestens 1 sein");
    }
    return List.of(new ItemAdded(id, product, quantity, unitPrice));
  }

  public List<OrderEvent> ship() {
    if (status == Status.SHIPPED) {
      throw new IllegalStateException("Bestellung ist bereits versandt");
    }
    if (itemCount == 0) {
      throw new IllegalStateException("Leere Bestellung kann nicht versandt werden");
    }
    return List.of(new OrderShipped(id));
  }

  private void apply(OrderEvent event) {
    switch (event) {
      case OrderPlaced placed -> {
        id = placed.orderId();
        status = Status.PLACED;
      }
      case ItemAdded _ -> itemCount++;
      case OrderShipped _ -> status = Status.SHIPPED;
    }
    version++;
  }

  public String id() {
    return id;
  }

  public Status status() {
    return status;
  }

  public int itemCount() {
    return itemCount;
  }

  /** Anzahl der angewendeten Events — die {@code expectedVersion} für den Event Store. */
  public long version() {
    return version;
  }
}
