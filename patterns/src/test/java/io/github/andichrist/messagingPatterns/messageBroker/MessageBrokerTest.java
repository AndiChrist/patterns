package io.github.andichrist.messagingPatterns.messageBroker;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/*
 Prüft die drei Zusagen, die das Message-Broker-Muster macht:

   1. Der Broker routet anhand des Nachrichtentyps — der Sender adressiert niemanden.
   2. Ein Typ kann mehrere Empfänger haben, und ein neuer Empfänger ändert nichts
      am Sender.
   3. Unzustellbare Nachrichten gehen an den Dead Letter Channel statt verloren.

 Die Empfänger sind hier Spies (siehe testing/testDoubles): sie zeichnen auf, was sie
 bekommen haben, und werden nach dem Exercise geprüft.
 */
class MessageBrokerTest {

  @Test
  void broker_stellt_nur_den_empfaengern_des_passenden_typs_zu() {
    var broker = new MessageBroker();
    List<String> orders = new ArrayList<>();
    List<String> invoices = new ArrayList<>();

    broker.register("order", message -> orders.add(message.payload()));
    broker.register("invoice", message -> invoices.add(message.payload()));

    broker.publish(new BrokerMessage("order", "Bestellung 4711"));

    assertEquals(List.of("Bestellung 4711"), orders);
    assertTrue(invoices.isEmpty(), "Buchhaltung darf die Bestellung nicht sehen");
  }

  @Test
  void ein_typ_kann_mehrere_empfaenger_haben_in_registrierungsreihenfolge() {
    var broker = new MessageBroker();
    List<String> zustellungen = new ArrayList<>();

    broker.register("order", _ -> zustellungen.add("Auftragsdienst"));
    broker.register("order", _ -> zustellungen.add("Lagerdienst"));

    int zugestellt = broker.publish(new BrokerMessage("order", "Bestellung 4711"));

    assertEquals(2, zugestellt);
    assertEquals(List.of("Auftragsdienst", "Lagerdienst"), zustellungen);
  }

  @Test
  void neuer_empfaenger_erfordert_keine_aenderung_am_sender() {
    var broker = new MessageBroker();
    List<String> zustellungen = new ArrayList<>();
    var nachricht = new BrokerMessage("shipment", "Lieferschein L-99");

    // Vorher: niemand hört auf "shipment".
    assertEquals(0, broker.publish(nachricht));

    // Der Empfänger klinkt sich beim Broker ein — der Sende-Aufruf bleibt identisch.
    broker.register("shipment", message -> zustellungen.add(message.payload()));

    assertEquals(1, broker.publish(nachricht));
    assertEquals(List.of("Lieferschein L-99"), zustellungen);
  }

  @Test
  void unzustellbare_nachricht_geht_an_den_dead_letter_channel() {
    var broker = new MessageBroker();
    List<BrokerMessage> deadLetters = new ArrayList<>();

    broker.register("order", _ -> { throw new AssertionError("falscher Empfänger"); });
    broker.setDeadLetterChannel(deadLetters::add);

    var nachricht = new BrokerMessage("unbekannt", "??");
    int zugestellt = broker.publish(nachricht);

    assertEquals(0, zugestellt);
    assertEquals(List.of(nachricht), deadLetters);
  }

  @Test
  void ohne_konfigurierten_dead_letter_channel_wird_die_nachricht_verworfen() {
    var broker = new MessageBroker();

    // Kein Empfänger, kein Dead Letter Channel: publish() darf trotzdem nicht scheitern.
    assertEquals(0, broker.publish(new BrokerMessage("unbekannt", "??")));
  }
}
