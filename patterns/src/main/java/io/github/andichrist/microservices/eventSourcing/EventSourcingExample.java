package io.github.andichrist.microservices.eventSourcing;

import java.math.BigDecimal;
import java.util.List;
import java.util.function.Function;

import static java.lang.System.out;

/*
 Das Muster "Event Sourcing" speichert nicht den aktuellen Zustand eines Objekts, sondern
 die lückenlose Folge der Ereignisse, die zu diesem Zustand geführt haben. Der Zustand
 selbst wird bei Bedarf berechnet, indem man die Ereignisse der Reihe nach erneut anwendet
 (replay). Beschrieben u. a. von Martin Fowler (bliki: EventSourcing), Greg Young und
 Chris Richardson (Microservices Patterns).

 Bekanntes Vorbild: das Kontobuch. Eine Bank speichert nicht "Kontostand 1.234 EUR",
 sondern jede einzelne Buchung; der Kontostand ist die Summe aller Buchungen. Auch Git
 funktioniert so — die Historie ist die Wahrheit, der Arbeitsstand wird daraus abgeleitet.

 Bausteine:

 1. Events: unveränderliche Fakten in der Vergangenheitsform ("Artikel hinzugefügt").
 2. Event Store: speichert Events nur anhängend (append-only), je Aggregat ein Strom.
 3. Aggregat: entscheidet anhand seines aus Events rekonstruierten Zustands, ob ein
    Befehl erlaubt ist, und erzeugt daraufhin neue Events.
 4. Optimistische Nebenläufigkeit: Beim Anhängen wird die gelesene Version mitgegeben.
    Hat jemand anderes dazwischen geschrieben, wird abgelehnt und neu entschieden.

 Was man gewinnt:

 - Vollständige Historie und Audit-Trail ohne Zusatzaufwand.
 - Zeitreise: den Zustand zu jedem früheren Zeitpunkt rekonstruieren.
 - Neue Auswertungen nachträglich — auch über Ereignisse, die schon Jahre alt sind.
 - Events lassen sich natürlich an andere Dienste verteilen (Event-Driven Architecture).

 Was es kostet:

 - Abfragen über viele Aggregate ("alle offenen Bestellungen") sind auf dem Event Store
   unmöglich teuer. Deshalb kommt Event Sourcing praktisch immer zusammen mit CQRS: eigene
   Lesemodelle, die aus den Events gespeist werden (siehe Paket cqrs).
 - Event-Schemata ändern sich, alte Events aber nicht: Versionierung und "Upcasting" nötig.
 - Lange Ströme werden beim Laden langsam: Snapshots als Abkürzung.
 - "Löschen" gibt es nicht — DSGVO verlangt z. B. Crypto-Shredding.

 In der Praxis: EventStoreDB, Axon Framework, Marten (.NET), Kafka als Event-Log.
 */
public class EventSourcingExample {

  public static void main(String[] args) {
    var store = new EventStore<OrderEvent>();
    store.subscribe(event -> out.println("  gespeichert: " + event));

    // Jeder Schritt: Geschichte laden, Zustand rekonstruieren, entscheiden, Events anhängen.
    store.append("B-1", 0, Order.place("B-1", "Erika Mustermann"));
    execute(store, "B-1", order -> order.addItem("Kaffee", 2, new BigDecimal("8.99")));
    execute(store, "B-1", order -> order.addItem("Tasse", 1, new BigDecimal("12.50")));
    execute(store, "B-1", Order::ship);

    var history = store.load("B-1");
    var now = Order.replay(history);
    out.printf("Heute:     %s, %d Positionen, Version %d%n", now.status(), now.itemCount(), now.version());

    // Zeitreise: der Zustand nach den ersten beiden Events.
    var then = Order.replay(history.subList(0, 2));
    out.printf("Damals:    %s, %d Positionen, Version %d%n", then.status(), then.itemCount(), then.version());

    // Eine Geschäftsregel greift auf dem rekonstruierten Zustand.
    try {
      execute(store, "B-1", order -> order.addItem("Zucker", 1, new BigDecimal("1.29")));
    } catch (IllegalStateException e) {
      out.println("Abgelehnt: " + e.getMessage());
    }

    // Zwei Bearbeiter lesen dieselbe Version — der zweite verliert.
    store.append("B-2", 0, Order.place("B-2", "Max Mustermann"));
    var alice = Order.replay(store.load("B-2"));
    var bob = Order.replay(store.load("B-2"));
    store.append("B-2", alice.version(), alice.addItem("Tee", 1, new BigDecimal("4.50")));
    try {
      store.append("B-2", bob.version(), bob.addItem("Milch", 1, new BigDecimal("1.19")));
    } catch (ConcurrencyException e) {
      out.println("Konflikt: " + e.getMessage() + " -> neu laden und erneut entscheiden");
    }
  }

  private static void execute(EventStore<OrderEvent> store, String orderId,
                              Function<Order, List<OrderEvent>> decision) {
    var order = Order.replay(store.load(orderId));
    store.append(orderId, order.version(), decision.apply(order));
  }
}
