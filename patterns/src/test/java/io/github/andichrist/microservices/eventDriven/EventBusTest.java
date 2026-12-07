package io.github.andichrist.microservices.eventDriven;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/*
 Prüft die Zustellgarantien des Busses: zeitversetzt, in Reihenfolge, nach Typ (auch
 Obertyp), und robust gegen einen fehlerhaften Empfänger. Die Events sind hier schlichte
 Records, unabhängig von der Shop-Domäne.
 */
class EventBusTest {

  sealed interface Signal { }
  record Ping(int n) implements Signal { }
  record Pong(int n) implements Signal { }

  private final EventBus<Signal> bus = new EventBus<>();
  private final List<Signal> received = new ArrayList<>();

  @Test
  void veroeffentlichen_stellt_erst_bei_dispatch_zu() {
    bus.subscribe(Ping.class, received::add);

    bus.publish(new Ping(1));

    assertTrue(received.isEmpty(), "der Sender wartet nicht auf die Empfänger");
    assertTrue(bus.hasPending());

    assertEquals(1, bus.dispatchAll());
    assertEquals(List.of(new Ping(1)), received);
    assertFalse(bus.hasPending());
  }

  @Test
  void empfaenger_bekommen_nur_ihren_typ() {
    List<Pong> pongs = new ArrayList<>();
    bus.subscribe(Ping.class, received::add);
    bus.subscribe(Pong.class, pongs::add);

    bus.publish(new Ping(1));
    bus.publish(new Pong(2));
    bus.dispatchAll();

    assertEquals(List.of(new Ping(1)), received);
    assertEquals(List.of(new Pong(2)), pongs);
  }

  @Test
  void abonnement_auf_den_obertyp_erhaelt_alle_events() {
    bus.subscribe(Signal.class, received::add);

    bus.publish(new Ping(1));
    bus.publish(new Pong(2));
    bus.dispatchAll();

    assertEquals(List.of(new Ping(1), new Pong(2)), received);
  }

  @Test
  void waehrend_der_zustellung_veroeffentlichte_events_kommen_hinten_in_die_schlange() {
    bus.subscribe(Ping.class, ping -> bus.publish(new Pong(ping.n())));
    bus.subscribe(Signal.class, received::add);

    bus.publish(new Ping(1));
    bus.publish(new Ping(2));
    int dispatched = bus.dispatchAll();

    // Breitensuche statt Rekursion: erst beide Pings, dann die daraus entstandenen Pongs.
    assertEquals(List.of(new Ping(1), new Ping(2), new Pong(1), new Pong(2)), received);
    assertEquals(4, dispatched);
  }

  @Test
  void fehlerhafter_empfaenger_landet_im_dead_letter_channel_und_stoert_die_anderen_nicht() {
    var failure = new IllegalStateException("kaputt");
    bus.subscribe(Ping.class, _ -> { throw failure; });
    bus.subscribe(Ping.class, received::add);

    bus.publish(new Ping(1));
    bus.dispatchAll();

    assertEquals(List.of(new Ping(1)), received);
    assertEquals(1, bus.deadLetters().size());
    assertEquals(new Ping(1), bus.deadLetters().getFirst().event());
    assertSame(failure, bus.deadLetters().getFirst().error());
  }

  @Test
  void event_ohne_empfaenger_wird_trotzdem_protokolliert() {
    bus.publish(new Ping(1));
    bus.dispatchAll();

    assertEquals(List.of(new Ping(1)), bus.publishedEvents());
    assertTrue(bus.deadLetters().isEmpty());
  }
}
