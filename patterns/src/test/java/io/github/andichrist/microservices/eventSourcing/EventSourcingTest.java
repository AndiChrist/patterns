package io.github.andichrist.microservices.eventSourcing;

import io.github.andichrist.microservices.eventSourcing.OrderEvent.ItemAdded;
import io.github.andichrist.microservices.eventSourcing.OrderEvent.OrderPlaced;
import io.github.andichrist.microservices.eventSourcing.OrderEvent.OrderShipped;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/*
 Prüft die beiden Bausteine von Event Sourcing getrennt:

   Order      — Zustand entsteht nur durch Replay; Entscheidungen erzeugen Events und
                setzen Geschäftsregeln durch, ohne selbst etwas zu verändern.
   EventStore — nur anhängen, Strom je Aggregat, optimistische Versionsprüfung,
                Abonnenten in Schreibreihenfolge.

 Die Aggregat-Tests brauchen keinen Event Store: Given = Geschichte, When = Entscheidung,
 Then = erwartete Events. Das ist die typische Testform für event-gesourcte Aggregate.
 */
class EventSourcingTest {

  private static final OrderPlaced PLACED = new OrderPlaced("B-1", "Erika");
  private static final ItemAdded COFFEE = new ItemAdded("B-1", "Kaffee", 2, new BigDecimal("8.99"));
  private static final OrderShipped SHIPPED = new OrderShipped("B-1");

  @Nested
  class OrderAggregate {

    @Test
    void zustand_entsteht_durch_replay_der_geschichte() {
      var order = Order.replay(List.of(PLACED, COFFEE, SHIPPED));

      assertEquals("B-1", order.id());
      assertEquals(Order.Status.SHIPPED, order.status());
      assertEquals(1, order.itemCount());
      assertEquals(3, order.version());
    }

    @Test
    void replay_eines_teils_der_geschichte_liefert_den_frueheren_zustand() {
      var order = Order.replay(List.of(PLACED, COFFEE, SHIPPED).subList(0, 2));

      assertEquals(Order.Status.PLACED, order.status());
      assertEquals(2, order.version());
    }

    @Test
    void entscheidung_liefert_events_und_veraendert_das_aggregat_nicht() {
      var order = Order.replay(List.of(PLACED));

      var events = order.addItem("Kaffee", 2, new BigDecimal("8.99"));

      assertEquals(List.of(COFFEE), events);
      assertEquals(0, order.itemCount(), "erst das Replay des Events ändert den Zustand");
      assertEquals(1, order.version());
    }

    @Test
    void versandte_bestellung_nimmt_keine_artikel_mehr_an() {
      var order = Order.replay(List.of(PLACED, COFFEE, SHIPPED));

      assertThrows(IllegalStateException.class, () -> order.addItem("Zucker", 1, BigDecimal.ONE));
    }

    @Test
    void leere_bestellung_kann_nicht_versandt_werden() {
      var order = Order.replay(List.of(PLACED));

      assertThrows(IllegalStateException.class, order::ship);
    }

    @Test
    void bestellung_wird_nicht_zweimal_versandt() {
      var order = Order.replay(List.of(PLACED, COFFEE, SHIPPED));

      assertThrows(IllegalStateException.class, order::ship);
    }

    @Test
    void menge_unter_eins_wird_abgelehnt() {
      var order = Order.replay(List.of(PLACED));

      assertThrows(IllegalArgumentException.class, () -> order.addItem("Kaffee", 0, BigDecimal.ONE));
    }

    @Test
    void ohne_geschichte_gibt_es_keine_bestellung() {
      assertThrows(IllegalArgumentException.class, () -> Order.replay(List.of()));
    }
  }

  @Nested
  class Store {

    private final EventStore<OrderEvent> store = new EventStore<>();

    @Test
    void stroeme_sind_je_aggregat_getrennt() {
      store.append("B-1", 0, List.of(PLACED, COFFEE));
      store.append("B-2", 0, List.of(new OrderPlaced("B-2", "Max")));

      assertEquals(List.of(PLACED, COFFEE), store.load("B-1"));
      assertEquals(1, store.load("B-2").size());
      assertTrue(store.load("B-3").isEmpty());
    }

    @Test
    void veraltete_version_wird_abgelehnt_und_nichts_geschrieben() {
      store.append("B-1", 0, List.of(PLACED));
      store.append("B-1", 1, List.of(COFFEE));

      // Ein zweiter Bearbeiter hat noch Version 1 gelesen.
      assertThrows(ConcurrencyException.class, () -> store.append("B-1", 1, List.of(SHIPPED)));

      assertEquals(List.of(PLACED, COFFEE), store.load("B-1"));
    }

    @Test
    void neuer_strom_erwartet_version_null() {
      store.append("B-1", 0, List.of(PLACED));

      assertThrows(ConcurrencyException.class, () -> store.append("B-1", 0, List.of(PLACED)));
    }

    @Test
    void abonnenten_erhalten_neue_events_in_schreibreihenfolge() {
      List<OrderEvent> received = new ArrayList<>();
      store.subscribe(received::add);

      store.append("B-1", 0, List.of(PLACED, COFFEE));
      store.append("B-1", 2, List.of(SHIPPED));

      assertEquals(List.of(PLACED, COFFEE, SHIPPED), received);
    }

    @Test
    void geladene_geschichte_ist_unveraenderlich() {
      store.append("B-1", 0, List.of(PLACED));

      assertThrows(UnsupportedOperationException.class, () -> store.load("B-1").add(SHIPPED));
      assertThrows(UnsupportedOperationException.class, () -> store.allEvents().clear());
    }

    @Test
    void alle_events_liefert_die_globale_reihenfolge_ueber_stroeme() {
      var otherOrder = new OrderPlaced("B-2", "Max");
      store.append("B-1", 0, List.of(PLACED));
      store.append("B-2", 0, List.of(otherOrder));
      store.append("B-1", 1, List.of(COFFEE));

      assertEquals(List.of(PLACED, otherOrder, COFFEE), store.allEvents());
    }
  }
}
