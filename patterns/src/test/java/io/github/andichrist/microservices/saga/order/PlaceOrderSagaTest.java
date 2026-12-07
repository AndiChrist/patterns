package io.github.andichrist.microservices.saga.order;

import io.github.andichrist.microservices.saga.SagaResult.Compensated;
import io.github.andichrist.microservices.saga.SagaResult.Completed;
import io.github.andichrist.microservices.saga.order.PlaceOrderSaga.OrderData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/*
 Prüft die Saga "Bestellung aufgeben" über alle vier Dienste: Nach jedem Ausgang muss das
 Gesamtsystem fachlich konsistent sein — entweder alles erledigt oder alles zurückgenommen.
 Für jeden Dienst gibt es einen Test, in dem genau er scheitert.
 */
class PlaceOrderSagaTest {

  private static final BigDecimal PRICE = new BigDecimal("249.00");
  private static final BigDecimal CREDIT = new BigDecimal("500.00");

  private OrderService orders;
  private InventoryService inventory;
  private ShippingService shipping;
  private PaymentService payments;
  private PlaceOrderSaga saga;

  @BeforeEach
  void setUp() {
    orders = new OrderService();
    inventory = new InventoryService();
    shipping = new ShippingService(Set.of("DE", "AT"));
    payments = new PaymentService();
    saga = new PlaceOrderSaga(orders, inventory, shipping, payments);

    inventory.addStock("Kaffeemaschine", 5);
    payments.setCreditLimit("Erika", CREDIT);
  }

  @Test
  void gelungene_saga_hinterlaesst_alle_dienste_im_erledigt_zustand() {
    assertInstanceOf(Completed.class, saga.execute(order("B-1", 1, PRICE, "DE")));

    assertEquals(OrderService.Status.APPROVED, orders.status("B-1"));
    assertTrue(inventory.isReserved("B-1"));
    assertTrue(shipping.isScheduled("B-1"));
    assertTrue(payments.isCharged("B-1"));
    assertEquals(4, inventory.available("Kaffeemaschine"));
    assertEquals(CREDIT.subtract(PRICE), payments.availableCredit("Erika"));
  }

  @Test
  void zu_wenig_ware_lehnt_nur_die_bestellung_ab() {
    var result = assertInstanceOf(Compensated.class, saga.execute(order("B-1", 6, PRICE, "DE")));

    assertEquals("Ware reservieren", result.failedStep());
    assertEquals(List.of("Bestellung anlegen"), result.compensatedSteps());
    assertEquals(OrderService.Status.REJECTED, orders.status("B-1"));
    assertEquals(5, inventory.available("Kaffeemaschine"));
  }

  @Test
  void nicht_belieferbares_land_gibt_die_reservierung_wieder_frei() {
    var result = assertInstanceOf(Compensated.class, saga.execute(order("B-1", 2, PRICE, "FR")));

    assertEquals("Versand planen", result.failedStep());
    assertEquals(List.of("Ware reservieren", "Bestellung anlegen"), result.compensatedSteps());
    assertFalse(inventory.isReserved("B-1"));
    assertEquals(5, inventory.available("Kaffeemaschine"));
    assertEquals(OrderService.Status.REJECTED, orders.status("B-1"));
  }

  @Test
  void ueberschrittenes_kreditlimit_nimmt_versand_reservierung_und_bestellung_zurueck() {
    var tooExpensive = new BigDecimal("500.01");

    var result = assertInstanceOf(Compensated.class, saga.execute(order("B-1", 1, tooExpensive, "AT")));

    assertEquals("Zahlung belasten", result.failedStep());
    assertEquals(List.of("Versand planen", "Ware reservieren", "Bestellung anlegen"),
        result.compensatedSteps());
    assertFalse(shipping.isScheduled("B-1"));
    assertFalse(inventory.isReserved("B-1"));
    assertFalse(payments.isCharged("B-1"));
    assertEquals(CREDIT, payments.availableCredit("Erika"));
    assertEquals(OrderService.Status.REJECTED, orders.status("B-1"));
  }

  @Test
  void doppelte_bestellnummer_laesst_die_bestehende_bestellung_unberuehrt() {
    saga.execute(order("B-1", 1, PRICE, "DE"));

    var result = assertInstanceOf(Compensated.class, saga.execute(order("B-1", 1, PRICE, "DE")));

    assertEquals("Bestellung anlegen", result.failedStep());
    assertEquals(OrderService.Status.APPROVED, orders.status("B-1"));
    assertEquals(4, inventory.available("Kaffeemaschine"));
  }

  @Test
  void eine_gescheiterte_saga_beeinflusst_eine_vorherige_gelungene_nicht() {
    saga.execute(order("B-1", 1, PRICE, "DE"));
    saga.execute(order("B-2", 1, PRICE, "FR"));

    assertEquals(OrderService.Status.APPROVED, orders.status("B-1"));
    assertEquals(OrderService.Status.REJECTED, orders.status("B-2"));
    assertEquals(4, inventory.available("Kaffeemaschine"));
    assertEquals(CREDIT.subtract(PRICE), payments.availableCredit("Erika"));
  }

  private static OrderData order(String orderId, int quantity, BigDecimal amount, String country) {
    return new OrderData(orderId, "Erika", "Kaffeemaschine", quantity, amount, country);
  }
}
