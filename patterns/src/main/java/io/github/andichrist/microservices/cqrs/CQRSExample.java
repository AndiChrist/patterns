package io.github.andichrist.microservices.cqrs;

import io.github.andichrist.microservices.cqrs.OrderCommand.AddItem;
import io.github.andichrist.microservices.cqrs.OrderCommand.PlaceOrder;
import io.github.andichrist.microservices.cqrs.OrderCommand.ShipOrder;
import io.github.andichrist.microservices.eventSourcing.EventStore;
import io.github.andichrist.microservices.eventSourcing.OrderEvent;

import java.math.BigDecimal;

import static java.lang.System.out;

/*
 Das Muster "Command-Query Responsibility Segregation" (CQRS) trennt das Ändern von Daten
 (Commands) und das Lesen von Daten (Queries) in zwei eigenständige Modelle. Der Begriff
 stammt von Greg Young; er überträgt Bertrand Meyers Prinzip "Command-Query Separation"
 (eine Methode ändert entweder etwas oder liefert etwas, nie beides) von der Methode auf die
 Architektur.

 Ausgangsproblem: Ein einziges Datenmodell soll zwei gegensätzliche Anforderungen erfüllen.
 Die Schreibseite braucht ein Modell, das Geschäftsregeln durchsetzt und konsistent bleibt.
 Die Leseseite braucht flache, vorberechnete Sichten, die zu Bildschirmen und Berichten
 passen — oft viele verschiedene. Ein Modell für beides wird zum Kompromiss, der keine
 Seite gut bedient.

 Lösung — zwei Seiten, verbunden über Events:

 1. Schreibseite (Command Side): nimmt Befehle an, prüft sie im Aggregat und hält das
    Ergebnis als Events fest (hier per Event Sourcing, siehe Paket eventSourcing). Sie
    bietet keine Abfragen an.

 2. Leseseite (Query Side): eine oder mehrere Projektionen abonnieren die Events und
    bauen daraus Lesemodelle, die genau auf ihre Abfragen zugeschnitten sind. Sie werden
    nie direkt beschrieben, nur aus Events abgeleitet.

 Folgen:

 - Lese- und Schreibseite lassen sich getrennt skalieren, speichern und optimieren
   (z. B. relationale Datenbank zum Schreiben, Suchindex zum Lesen).
 - Lesemodelle sind wegwerfbar: Verwerfen und aus allen Events neu aufbauen.
 - Werden Events asynchron zugestellt, ist die Leseseite nur letztlich konsistent
   (eventually consistent): direkt nach einem Befehl kann eine Abfrage noch den alten
   Stand liefern. Hier läuft alles synchron in einem Prozess, daher sieht man das nicht.
 - Mehr bewegliche Teile. Für einfache CRUD-Anwendungen lohnt sich CQRS nicht.

 CQRS braucht kein Event Sourcing — die Schreibseite kann auch eine klassische Tabelle
 pflegen und die Lesemodelle per Trigger oder Outbox aktualisieren. Die Kombination ist
 aber verbreitet, weil Event Sourcing die Events ohnehin liefert und ohne CQRS kaum
 abfragbar ist.

 In der Praxis: Axon Framework, EventStoreDB mit Projektionen, Kafka + Kafka Streams.
 */
public class CQRSExample {

  public static void main(String[] args) {
    var store = new EventStore<OrderEvent>();

    // Leseseite: zwei unabhängige Lesemodelle aus denselben Events.
    var summaries = new OrderSummaryProjection();
    var revenue = new CustomerRevenueProjection();
    store.subscribe(summaries);
    store.subscribe(revenue);

    // Schreibseite: nur Befehle, keine Rückgabewerte.
    var commands = new OrderCommandHandler(store);
    commands.handle(new PlaceOrder("B-1", "Erika"));
    commands.handle(new AddItem("B-1", "Kaffee", 2, new BigDecimal("8.99")));
    commands.handle(new AddItem("B-1", "Tasse", 1, new BigDecimal("12.50")));
    commands.handle(new ShipOrder("B-1"));

    commands.handle(new PlaceOrder("B-2", "Erika"));
    commands.handle(new AddItem("B-2", "Tee", 3, new BigDecimal("4.50")));

    // Abfragen gehen ausschließlich an die Lesemodelle.
    out.println("B-1:          " + summaries.findById("B-1").orElseThrow());
    out.println("Offen:        " + summaries.openOrders());
    out.println("Umsatz Erika: " + revenue.revenueOf("Erika") + " EUR (nur Versandtes)");

    // Ein abgelehnter Befehl erzeugt kein Event — die Lesemodelle bleiben unberührt.
    try {
      commands.handle(new AddItem("B-1", "Zucker", 1, new BigDecimal("1.29")));
    } catch (IllegalStateException e) {
      out.println("Abgelehnt:    " + e.getMessage());
    }

    // Ein nachträglich eingeführtes Lesemodell wird aus der Geschichte aufgebaut.
    var lateRevenue = new CustomerRevenueProjection();
    store.allEvents().forEach(lateRevenue);
    out.println("Neu aufgebaut: Umsatz Erika " + lateRevenue.revenueOf("Erika") + " EUR");
  }
}
