package io.github.andichrist.microservices.eventDriven;

import io.github.andichrist.microservices.eventDriven.ShopEvent.OrderDetails;
import io.github.andichrist.microservices.saga.order.InventoryService;
import io.github.andichrist.microservices.saga.order.OrderService;
import io.github.andichrist.microservices.saga.order.OrderService.Status;
import io.github.andichrist.microservices.saga.order.PaymentService;
import io.github.andichrist.microservices.saga.order.ShippingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/*
 Prüft den Bestellablauf als Choreografie. Dieselben Ausgänge wie in PlaceOrderSagaTest —
 nur dass hier kein Orchestrator steuert, sondern die Dienste auf Ereignisse reagieren.
 Deshalb wird jeweils erst mit dispatchAll() alles zugestellt und dann das Gesamtsystem
 geprüft. Zusätzlich: die Ereigniskette selbst, letztliche Konsistenz und die
 Erweiterbarkeit um einen neuen Empfänger.
 */
class OrderChoreographyTest {

  private static final BigDecimal PRICE = new BigDecimal("249.00");
  private static final BigDecimal CREDIT = new BigDecimal("500.00");

  private EventBus<ShopEvent> bus;
  private OrderService orders;
  private InventoryService inventory;
  private ShippingService shipping;
  private PaymentService payments;
  private OrderHandler orderDesk;
  private NotificationService notifications;

  @BeforeEach
  void setUp() {
    bus = new EventBus<>();
    orders = new OrderService();
    inventory = new InventoryService();
    shipping = new ShippingService(Set.of("DE", "AT"));
    payments = new PaymentService();
    inventory.addStock("Kaffeemaschine", 5);
    payments.setCreditLimit("Erika", CREDIT);

    orderDesk = new OrderHandler(bus, orders);
    new InventoryHandler(bus, inventory);
    new ShippingHandler(bus, shipping);
    new PaymentHandler(bus, payments);
    notifications = new NotificationService(bus);
  }

  @Test
  void bestellung_ist_bis_zur_verarbeitung_der_events_offen() {
    orderDesk.place(order("B-1", 1, PRICE, "DE"));

    assertEquals(Status.PENDING, orders.status("B-1"));
    assertFalse(inventory.isReserved("B-1"), "noch hat niemand reagiert");

    bus.dispatchAll();

    assertEquals(Status.APPROVED, orders.status("B-1"));
  }

  @Test
  void gelungene_bestellung_durchlaeuft_die_erwartete_ereigniskette() {
    orderDesk.place(order("B-1", 1, PRICE, "DE"));
    bus.dispatchAll();

    assertEquals(List.of("OrderPlaced", "StockReserved", "ShipmentScheduled", "PaymentCompleted",
        "OrderApproved"), eventNames());
    assertTrue(inventory.isReserved("B-1"));
    assertTrue(shipping.isScheduled("B-1"));
    assertTrue(payments.isCharged("B-1"));
    assertEquals(List.of("An Erika: Bestellung B-1 ist bestätigt"), notifications.sentMessages());
  }

  @Test
  void zu_wenig_ware_lehnt_die_bestellung_ab() {
    orderDesk.place(order("B-1", 6, PRICE, "DE"));
    bus.dispatchAll();

    assertEquals(List.of("OrderPlaced", "StockUnavailable", "OrderRejected"), eventNames());
    assertEquals(Status.REJECTED, orders.status("B-1"));
    assertEquals(5, inventory.available("Kaffeemaschine"));
  }

  @Test
  void nicht_belieferbares_land_gibt_die_reservierung_wieder_frei() {
    orderDesk.place(order("B-1", 2, PRICE, "FR"));
    bus.dispatchAll();

    assertEquals(Status.REJECTED, orders.status("B-1"));
    assertFalse(inventory.isReserved("B-1"));
    assertEquals(5, inventory.available("Kaffeemaschine"));
  }

  @Test
  void ueberschrittenes_kreditlimit_nimmt_versand_und_reservierung_zurueck() {
    orderDesk.place(order("B-1", 1, new BigDecimal("500.01"), "AT"));
    bus.dispatchAll();

    assertEquals(Status.REJECTED, orders.status("B-1"));
    assertFalse(shipping.isScheduled("B-1"));
    assertFalse(inventory.isReserved("B-1"));
    assertFalse(payments.isCharged("B-1"));
    assertEquals(5, inventory.available("Kaffeemaschine"));
    assertEquals(CREDIT, payments.availableCredit("Erika"));
    assertEquals(1, notifications.sentMessages().size());
    assertTrue(notifications.sentMessages().getFirst().contains("abgelehnt"));
  }

  @Test
  void mehrere_bestellungen_laufen_verschraenkt_und_beeinflussen_sich_nur_ueber_gemeinsame_bestaende() {
    // Das Kreditlimit reicht für genau eine der beiden Bestellungen.
    payments.setCreditLimit("Erika", new BigDecimal("300.00"));

    orderDesk.place(order("B-1", 1, PRICE, "DE"));
    orderDesk.place(order("B-2", 1, PRICE, "AT"));
    bus.dispatchAll();

    assertEquals(Status.APPROVED, orders.status("B-1"));
    assertEquals(Status.REJECTED, orders.status("B-2"));
    assertEquals(4, inventory.available("Kaffeemaschine"));
    assertTrue(bus.deadLetters().isEmpty());
  }

  @Test
  void neuer_empfaenger_klinkt_sich_ein_ohne_dass_ein_dienst_geaendert_wird() {
    List<String> revenueLog = new ArrayList<>();
    bus.subscribe(ShopEvent.PaymentCompleted.class,
        e -> revenueLog.add(e.order().orderId() + ": " + e.order().amount()));

    orderDesk.place(order("B-1", 1, PRICE, "DE"));
    bus.dispatchAll();

    assertEquals(List.of("B-1: 249.00"), revenueLog);
  }

  private List<String> eventNames() {
    return bus.publishedEvents().stream().map(e -> e.getClass().getSimpleName()).toList();
  }

  private static OrderDetails order(String orderId, int quantity, BigDecimal amount, String country) {
    return new OrderDetails(orderId, "Erika", "Kaffeemaschine", quantity, amount, country);
  }
}
