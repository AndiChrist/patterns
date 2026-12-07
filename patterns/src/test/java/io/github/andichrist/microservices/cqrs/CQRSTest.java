package io.github.andichrist.microservices.cqrs;

import io.github.andichrist.microservices.cqrs.OrderCommand.AddItem;
import io.github.andichrist.microservices.cqrs.OrderCommand.PlaceOrder;
import io.github.andichrist.microservices.cqrs.OrderCommand.ShipOrder;
import io.github.andichrist.microservices.cqrs.OrderSummaryProjection.OrderSummary;
import io.github.andichrist.microservices.eventSourcing.EventStore;
import io.github.andichrist.microservices.eventSourcing.OrderEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/*
 Prüft die Zusagen von CQRS über beide Seiten hinweg:

   1. Befehle wirken nur über Events auf die Leseseite.
   2. Mehrere Lesemodelle entstehen unabhängig voneinander aus denselben Events.
   3. Abgelehnte Befehle hinterlassen keine Spur — weder im Store noch in Lesemodellen.
   4. Lesemodelle sind wegwerfbar: aus allen Events neu aufgebaut, ergeben sie dasselbe.

 Alles läuft in einem Prozess und synchron, daher sind die Lesemodelle sofort aktuell.
 */
class CQRSTest {

  private EventStore<OrderEvent> store;
  private OrderCommandHandler commands;
  private OrderSummaryProjection summaries;
  private CustomerRevenueProjection revenue;

  @BeforeEach
  void setUp() {
    store = new EventStore<>();
    summaries = new OrderSummaryProjection();
    revenue = new CustomerRevenueProjection();
    store.subscribe(summaries);
    store.subscribe(revenue);
    commands = new OrderCommandHandler(store);
  }

  @Test
  void befehle_aktualisieren_das_uebersichts_lesemodell() {
    commands.handle(new PlaceOrder("B-1", "Erika"));
    commands.handle(new AddItem("B-1", "Kaffee", 2, new BigDecimal("8.99")));
    commands.handle(new AddItem("B-1", "Tasse", 1, new BigDecimal("12.50")));

    assertEquals(Optional.of(new OrderSummary("B-1", "Erika", 3, new BigDecimal("30.48"), false)),
        summaries.findById("B-1"));
  }

  @Test
  void zwei_lesemodelle_schneiden_dieselben_events_unterschiedlich() {
    placeOrderWithTea("B-1", "Erika", 2);
    commands.handle(new ShipOrder("B-1"));
    placeOrderWithTea("B-2", "Erika", 5);

    // Übersicht: nur B-2 ist noch offen.
    assertEquals(List.of("B-2"), summaries.openOrders().stream().map(OrderSummary::orderId).toList());

    // Umsatz: nur das Versandte zählt, B-2 noch nicht.
    assertEquals(new BigDecimal("9.00"), revenue.revenueOf("Erika"));
  }

  @Test
  void abgelehnter_befehl_erzeugt_kein_event_und_aendert_kein_lesemodell() {
    placeOrderWithTea("B-1", "Erika", 1);
    commands.handle(new ShipOrder("B-1"));
    var before = summaries.findById("B-1");
    int eventsBefore = store.allEvents().size();

    assertThrows(IllegalStateException.class,
        () -> commands.handle(new AddItem("B-1", "Zucker", 1, BigDecimal.ONE)));

    assertEquals(eventsBefore, store.allEvents().size());
    assertEquals(before, summaries.findById("B-1"));
  }

  @Test
  void befehl_an_unbekannte_bestellung_wird_abgelehnt() {
    assertThrows(IllegalArgumentException.class, () -> commands.handle(new ShipOrder("B-404")));
  }

  @Test
  void bestellung_kann_nicht_doppelt_angelegt_werden() {
    commands.handle(new PlaceOrder("B-1", "Erika"));

    assertThrows(IllegalStateException.class, () -> commands.handle(new PlaceOrder("B-1", "Max")));
    assertEquals("Erika", summaries.findById("B-1").orElseThrow().customer());
  }

  @Test
  void neu_aufgebautes_lesemodell_entspricht_dem_live_gepflegten() {
    placeOrderWithTea("B-1", "Erika", 2);
    commands.handle(new ShipOrder("B-1"));
    placeOrderWithTea("B-2", "Max", 1);

    var rebuiltSummaries = new OrderSummaryProjection();
    var rebuiltRevenue = new CustomerRevenueProjection();
    store.allEvents().forEach(rebuiltSummaries.andThen(rebuiltRevenue));

    assertEquals(summaries.findById("B-1"), rebuiltSummaries.findById("B-1"));
    assertEquals(summaries.openOrders(), rebuiltSummaries.openOrders());
    assertEquals(revenue.revenueOf("Erika"), rebuiltRevenue.revenueOf("Erika"));
  }

  private void placeOrderWithTea(String orderId, String customer, int quantity) {
    commands.handle(new PlaceOrder(orderId, customer));
    commands.handle(new AddItem(orderId, "Tee", quantity, new BigDecimal("4.50")));
  }
}
