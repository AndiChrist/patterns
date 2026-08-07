package io.github.andichrist.messagingPatterns.messageBroker;

import static java.lang.System.out;

/*
 Das "Message Broker" Muster stammt aus dem Buch "Enterprise Integration Patterns" von
 Gregor Hohpe und Bobby Woolf (Kapitel 7, Message Routing). Es beantwortet die Frage:
 Wie entkoppelt man das Ziel einer Nachricht vom Sender, ohne die Vorteile der
 Nachrichtenübermittlung aufzugeben?

 Ausgangsproblem: Verbindet man n Anwendungen direkt miteinander (point-to-point), entstehen
 im schlimmsten Fall n*(n-1)/2 Verbindungen. Jede neue Anwendung zwingt alle bestehenden zu
 Änderungen, und das Wissen darüber, wer mit wem redet, ist über das ganze System verstreut.

 Lösung: Alle Anwendungen sprechen nur noch mit einer zentralen Vermittlungsstelle, dem
 Broker (Hub-and-Spoke-Topologie). Der Broker nimmt eingehende Nachrichten entgegen,
 entscheidet anhand ihres Inhalts oder Typs, wer sie bekommt, und stellt sie zu. Aus n²
 Verbindungen werden n Verbindungen zum Hub.

 Wichtige Eigenschaften:

 1. Entkopplung: Der Sender adressiert keinen Empfänger, sondern beschreibt nur die
    Nachricht. Der Empfänger kennt den Sender nicht.

 2. Zentrale Routing-Logik: Das Wissen "welche Nachricht geht wohin" liegt an genau einer
    Stelle und ist dort änderbar, ohne die angeschlossenen Systeme anzufassen.

 3. Erweiterbarkeit: Ein neuer Empfänger registriert sich beim Broker. Kein bestehender
    Sender und kein bestehender Empfänger muss angepasst werden.

 4. Zentrale Stelle für Querschnittsthemen: Protokollierung, Fehlerbehandlung und der
    Dead Letter Channel für unzustellbare Nachrichten sitzen im Broker.

 Abgrenzung zu benachbarten Mustern:

 - Message Router: routet eine Nachricht auf einen von mehreren Kanälen. Der Broker ist
   die Verallgemeinerung — ein Hub, der aus vielen solchen Routern besteht.
 - Message Bus: dezentral. Gemeinsame Infrastruktur plus gemeinsames Kommando-Vokabular,
   aber ohne zentrale Routing-Logik. Der Broker zentralisiert genau diese Logik.
 - Mediator (GoF): das objektorientierte Pendant innerhalb eines Prozesses.
 - Publish-Subscribe: eine Verteilungsstrategie, kein Vermittler.

 Der Preis des Musters: Der Broker ist ein Single Point of Failure und kann zum Engpass
 werden. Wandert zu viel Fachlogik in ihn hinein, entsteht der als "Enterprise Service Bus
 als Monolith" bekannte Anti-Pattern-Fall.

 Dieses Beispiel zeigt den Broker handgeschrieben, damit die Mechanik sichtbar bleibt. Die
 Variante mit Apache Camel im Unterpaket "camel" zeigt dasselbe Muster so, wie man es in
 der Praxis umsetzt.
 */
public class MessageBrokerExample {

  public static void main(String[] args) {
    var broker = new MessageBroker();

    // Empfänger registrieren sich beim Broker. Sie kennen einander nicht.
    broker.register("order", message -> out.printf("Auftragsdienst: %s%n", message.payload()));
    broker.register("order", message -> out.printf("Lagerdienst:    %s%n", message.payload()));
    broker.register("invoice", message -> out.printf("Buchhaltung:    %s%n", message.payload()));
    broker.setDeadLetterChannel(
        message -> out.printf("Unzustellbar (%s): %s%n", message.type(), message.payload()));

    // Der Sender kennt nur den Broker, nicht die Empfänger.
    broker.publish(new BrokerMessage("order", "Bestellung 4711"));
    broker.publish(new BrokerMessage("invoice", "Rechnung R-2026-0815"));
    broker.publish(new BrokerMessage("shipment", "Lieferschein L-99"));

    // Ein neuer Empfänger kommt hinzu — kein Sender-Code ändert sich.
    broker.register("shipment", message -> out.printf("Versanddienst:  %s%n", message.payload()));
    broker.publish(new BrokerMessage("shipment", "Lieferschein L-100"));
  }
}
