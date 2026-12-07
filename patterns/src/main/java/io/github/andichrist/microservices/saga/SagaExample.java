package io.github.andichrist.microservices.saga;

import io.github.andichrist.microservices.saga.order.InventoryService;
import io.github.andichrist.microservices.saga.order.OrderService;
import io.github.andichrist.microservices.saga.order.PaymentService;
import io.github.andichrist.microservices.saga.order.PlaceOrderSaga;
import io.github.andichrist.microservices.saga.order.PlaceOrderSaga.OrderData;
import io.github.andichrist.microservices.saga.order.ShippingService;

import java.math.BigDecimal;
import java.util.Set;

import static java.lang.System.out;

/*
 Das Muster "Saga" geht auf Hector Garcia-Molina und Kenneth Salem zurück ("Sagas", 1987)
 und ist durch Microservices wieder aktuell geworden (Chris Richardson, Microservices
 Patterns, Kapitel 4).

 Ausgangsproblem: Ein Geschäftsvorgang berührt mehrere Dienste, und jeder Dienst hat seine
 eigene Datenbank. Eine gemeinsame ACID-Transaktion über alle gibt es nicht — verteilte
 Transaktionen (Two-Phase Commit) sind langsam, koppeln die Verfügbarkeit aller Beteiligten
 aneinander und werden von vielen Datenbanken und Brokern gar nicht unterstützt.

 Lösung: Den Vorgang in eine Folge lokaler Transaktionen zerlegen, je eine pro Dienst.
 Jede wird sofort festgeschrieben. Scheitert ein Schritt, werden die bereits erledigten
 Schritte durch Ausgleichsaktionen (compensating transactions) in umgekehrter Reihenfolge
 fachlich zurückgenommen: Reservierung freigeben, Zahlung erstatten, Bestellung ablehnen.

 Zwei Arten der Koordination:

 1. Orchestrierung (dieses Beispiel): Ein zentraler Orchestrator kennt die Schritte und
    ruft die Dienste der Reihe nach auf. Der Ablauf steht an einer Stelle, ist leicht zu
    verstehen und zu testen. Der Orchestrator darf aber nicht zur Fachlogik-Zentrale werden.

 2. Choreografie: Es gibt keinen Dirigenten. Jeder Dienst reagiert auf Events der anderen
    und veröffentlicht eigene ("Ware reserviert" -> Zahlungsdienst belastet). Lose
    gekoppelt, aber der Gesamtablauf ist nirgends aufgeschrieben und schwer zu überblicken.

 Begriffe für den Entwurf:

 - Kompensierbare Schritte: können zurückgenommen werden, kommen zuerst.
 - Pivot-Schritt: der Punkt ohne Wiederkehr. Gelingt er, läuft die Saga bis zum Ende.
 - Wiederholbare Schritte (retriable): nach dem Pivot; sie dürfen nicht scheitern und
   werden notfalls wiederholt, bis sie gelingen.

 Was fehlt gegenüber ACID: die Isolation. Andere sehen Zwischenzustände. Gegenmittel sind
 u. a. der semantische Lock (Status PENDING, siehe OrderService), kommutative Updates und
 das erneute Lesen von Werten vor der Entscheidung.

 Ausgleichsaktionen müssen idempotent sein, weil sie in der Praxis wiederholt werden, bis
 sie gelingen. Und der Orchestrator muss seinen Fortschritt persistent speichern, damit
 er nach einem Absturz weitermachen kann — beides lässt dieses Beispiel weg.

 In der Praxis: Temporal, Camunda, Axon Saga, AWS Step Functions; Choreografie über Kafka.
 */
public class SagaExample {

  public static void main(String[] args) {
    var orders = new OrderService();
    var inventory = new InventoryService();
    var shipping = new ShippingService(Set.of("DE", "AT", "CH"));
    var payments = new PaymentService();
    var saga = new PlaceOrderSaga(orders, inventory, shipping, payments);

    inventory.addStock("Kaffeemaschine", 5);
    payments.setCreditLimit("Erika", new BigDecimal("500.00"));

    run(saga, orders, new OrderData("B-1", "Erika", "Kaffeemaschine", 1, new BigDecimal("249.00"), "DE"));
    run(saga, orders, new OrderData("B-2", "Erika", "Kaffeemaschine", 1, new BigDecimal("249.00"), "FR"));
    run(saga, orders, new OrderData("B-3", "Erika", "Kaffeemaschine", 2, new BigDecimal("498.00"), "AT"));

    out.printf("%nLager: %d Kaffeemaschinen, Kreditlimit Erika: %s EUR%n",
        inventory.available("Kaffeemaschine"), payments.availableCredit("Erika"));
  }

  private static void run(PlaceOrderSaga saga, OrderService orders, OrderData data) {
    SagaResult result = saga.execute(data);
    String outcome = switch (result) {
      case SagaResult.Completed _ -> "abgeschlossen";
      case SagaResult.Compensated c -> "gescheitert bei '%s' (%s), ausgeglichen: %s"
          .formatted(c.failedStep(), c.cause().getMessage(), c.compensatedSteps());
      case SagaResult.CompensationFailed c -> "INKONSISTENT, Ausgleich hängt bei '%s'"
          .formatted(c.stuckStep());
    };
    out.printf("%s -> %s, Status %s%n", data.orderId(), outcome, orders.status(data.orderId()));
  }
}
