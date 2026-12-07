package io.github.andichrist.microservices.eventDriven;

import io.github.andichrist.microservices.eventDriven.ShopEvent.OrderDetails;
import io.github.andichrist.microservices.saga.order.InventoryService;
import io.github.andichrist.microservices.saga.order.OrderService;
import io.github.andichrist.microservices.saga.order.PaymentService;
import io.github.andichrist.microservices.saga.order.ShippingService;

import java.math.BigDecimal;
import java.util.Set;

import static java.lang.System.out;

/*
 "Event-Driven Architecture" (ereignisgesteuerte Architektur) ist eher ein Architekturstil
 als ein einzelnes Muster: Dienste arbeiten zusammen, indem sie Ereignisse veröffentlichen
 und auf die Ereignisse anderer reagieren, statt einander direkt aufzurufen.

 Ausgangsproblem: Bei direkten Aufrufen muss jeder Dienst wissen, wen er wann aufruft. Der
 Aufrufer wartet auf die Antwort, ist von der Verfügbarkeit des Aufgerufenen abhängig, und
 jeder neue Interessent ("schick auch noch eine Mail") ändert den Code des Aufrufers.

 Lösung: Ein Dienst verkündet, was bei ihm passiert ist ("Ware reserviert") — an niemanden
 bestimmten. Ein Broker oder Bus stellt die Ereignisse allen zu, die sich dafür
 interessieren (siehe messagingPatterns/messageBroker und behavioral/observer im Kleinen).

 Martin Fowler unterscheidet vier Ausprägungen, die oft verwechselt werden:

 1. Event Notification: "Es ist etwas passiert", fast ohne Daten. Wer mehr wissen will,
    fragt beim Absender nach.
 2. Event-Carried State Transfer: das Ereignis trägt alle nötigen Daten mit; Empfänger
    brauchen den Absender nicht. So in diesem Beispiel (OrderDetails in jedem Event).
 3. Event Sourcing: Ereignisse sind die gespeicherte Wahrheit (siehe Paket eventSourcing).
 4. CQRS: oft mit Ereignissen verbunden, aber ein eigenständiges Muster (siehe Paket cqrs).

 Dieses Beispiel zeigt denselben Bestellablauf wie das Paket saga, aber als Choreografie:
 Kein Orchestrator, jeder Dienst reagiert auf das vorige Ereignis.

   OrderPlaced -> Lager -> StockReserved -> Versand -> ShipmentScheduled -> Zahlung
     -> PaymentCompleted -> Bestellung -> OrderApproved -> Benachrichtigung

 Fehler-Ereignisse (StockUnavailable, ShipmentRejected, PaymentFailed) lösen die Ausgleiche
 in den betroffenen Diensten aus.

 Gewinn: lose Kopplung, unabhängige Verfügbarkeit, neue Empfänger ohne Codeänderung beim
 Sender, natürliche Skalierung über Warteschlangen.

 Preis:
 - Der Gesamtablauf steht nirgends — man muss ihn aus den Abonnements rekonstruieren.
   Verteiltes Tracing und Event-Kataloge werden Pflicht.
 - Letztliche Konsistenz: Direkt nach der Bestellung ist das Ergebnis noch offen
   (PENDING); im Beispiel sichtbar vor dispatchAll().
 - Zustellung "mindestens einmal": Empfänger müssen Duplikate verkraften (idempotent sein).
 - Zyklen und Event-Kaskaden sind leicht gebaut und schwer zu finden.

 In der Praxis: Apache Kafka, RabbitMQ, AWS EventBridge/SNS/SQS, Spring Cloud Stream.
 */
public class EventDrivenExample {

  public static void main(String[] args) {
    var bus = new EventBus<ShopEvent>();

    var orders = new OrderService();
    var inventory = new InventoryService();
    var payments = new PaymentService();
    inventory.addStock("Kaffeemaschine", 5);
    payments.setCreditLimit("Erika", new BigDecimal("300.00"));

    // Jeder Dienst schließt sich nur an den Bus an — keiner kennt einen anderen.
    var orderDesk = new OrderHandler(bus, orders);
    new InventoryHandler(bus, inventory);
    new ShippingHandler(bus, new ShippingService(Set.of("DE", "AT", "CH")));
    new PaymentHandler(bus, payments);
    var notifications = new NotificationService(bus);
    bus.subscribe(ShopEvent.class, e -> out.printf("  [%s] %s%n", e.order().orderId(), e.getClass().getSimpleName()));

    orderDesk.place(new OrderDetails("B-1", "Erika", "Kaffeemaschine", 1, new BigDecimal("249.00"), "DE"));
    orderDesk.place(new OrderDetails("B-2", "Erika", "Kaffeemaschine", 1, new BigDecimal("249.00"), "AT"));

    out.printf("Direkt nach der Bestellung: B-1 %s, B-2 %s%n", orders.status("B-1"), orders.status("B-2"));
    out.println("Ereignisse werden verarbeitet:");
    bus.dispatchAll();
    out.printf("Danach: B-1 %s, B-2 %s%n", orders.status("B-1"), orders.status("B-2"));

    out.println("Benachrichtigungen:");
    notifications.sentMessages().forEach(message -> out.println("  " + message));
    out.printf("Lager: %d, Kreditlimit Erika: %s EUR%n",
        inventory.available("Kaffeemaschine"), payments.availableCredit("Erika"));
  }
}
