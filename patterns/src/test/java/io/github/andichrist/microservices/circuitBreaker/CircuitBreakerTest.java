package io.github.andichrist.microservices.circuitBreaker;

import io.github.andichrist.microservices.circuitBreaker.CircuitBreaker.State;
import io.github.andichrist.microservices.circuitBreaker.CircuitBreakerExample.SettableClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/*
 Prüft den Zustandsautomaten des Circuit Breakers:

   CLOSED --(Schwelle erreicht)--> OPEN --(Wartezeit um)--> HALF_OPEN --(Probe ok)--> CLOSED
                                                                     --(Probe fehlt)--> OPEN

 Die Zeit läuft über eine von Hand gestellte Uhr — kein Thread.sleep, kein Timing-Glück.
 */
class CircuitBreakerTest {

  private static final Duration OPEN_DURATION = Duration.ofSeconds(30);

  private SettableClock clock;
  private CircuitBreaker breaker;
  private AtomicInteger serviceCalls;

  @BeforeEach
  void setUp() {
    clock = new SettableClock(Instant.parse("2026-01-01T12:00:00Z"));
    breaker = new CircuitBreaker(3, OPEN_DURATION, clock);
    serviceCalls = new AtomicInteger();
  }

  @Test
  void bleibt_geschlossen_solange_die_fehlerschwelle_nicht_erreicht_ist() {
    failTimes(2);

    assertEquals(State.CLOSED, breaker.state());
    assertEquals("ok", breaker.call(this::healthyService));
  }

  @Test
  void ein_erfolg_setzt_den_fehlerzaehler_zurueck() {
    failTimes(2);
    breaker.call(this::healthyService);
    failTimes(2);

    // Insgesamt 4 Fehler, aber nie 3 in Folge.
    assertEquals(State.CLOSED, breaker.state());
  }

  @Test
  void oeffnet_bei_erreichter_schwelle_und_ruft_den_dienst_nicht_mehr_auf() {
    failTimes(3);
    assertEquals(State.OPEN, breaker.state());

    int callsBefore = serviceCalls.get();
    assertThrows(CallNotPermittedException.class, () -> breaker.call(this::healthyService));

    assertEquals(callsBefore, serviceCalls.get(), "fail fast: der Dienst darf nicht gerufen werden");
  }

  @Test
  void bleibt_offen_bis_die_wartezeit_vollstaendig_abgelaufen_ist() {
    failTimes(3);

    clock.advance(OPEN_DURATION.minusMillis(1));

    assertThrows(CallNotPermittedException.class, () -> breaker.call(this::healthyService));
    assertEquals(State.OPEN, breaker.state());
  }

  @Test
  void erfolgreiche_probe_nach_der_wartezeit_schliesst_den_breaker() {
    failTimes(3);
    clock.advance(OPEN_DURATION);

    assertEquals("ok", breaker.call(this::healthyService));
    assertEquals(State.CLOSED, breaker.state());
  }

  @Test
  void fehlgeschlagene_probe_oeffnet_sofort_wieder_fuer_die_volle_wartezeit() {
    failTimes(3);
    clock.advance(OPEN_DURATION);

    // Ein einziger Fehler in HALF_OPEN genügt, die Schwelle gilt hier nicht.
    assertThrows(IllegalStateException.class, () -> breaker.call(this::brokenService));
    assertEquals(State.OPEN, breaker.state());

    clock.advance(OPEN_DURATION.minusMillis(1));
    assertThrows(CallNotPermittedException.class, () -> breaker.call(this::healthyService));
  }

  @Test
  void waehrend_einer_laufenden_probe_werden_weitere_aufrufe_abgewiesen() {
    failTimes(3);
    clock.advance(OPEN_DURATION);

    String result = breaker.call(() -> {
      // Mitten im Probe-Aufruf versucht ein zweiter Aufrufer sein Glück.
      assertEquals(State.HALF_OPEN, breaker.state());
      assertThrows(CallNotPermittedException.class, () -> breaker.call(this::healthyService));
      return "probe ok";
    });

    assertEquals("probe ok", result);
    assertEquals(State.CLOSED, breaker.state());
  }

  private void failTimes(int times) {
    for (int i = 0; i < times; i++) {
      assertThrows(IllegalStateException.class, () -> breaker.call(this::brokenService));
    }
  }

  private String healthyService() {
    serviceCalls.incrementAndGet();
    return "ok";
  }

  private String brokenService() {
    serviceCalls.incrementAndGet();
    throw new IllegalStateException("Dienst nicht erreichbar");
  }
}
