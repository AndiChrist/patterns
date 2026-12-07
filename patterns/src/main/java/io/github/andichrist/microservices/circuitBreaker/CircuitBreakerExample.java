package io.github.andichrist.microservices.circuitBreaker;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

import static java.lang.System.out;

/*
 Das Muster "Circuit Breaker" (Schutzschalter) wurde von Michael T. Nygard in "Release It!"
 bekannt gemacht und von Martin Fowler (bliki: CircuitBreaker) weiter verbreitet.

 Ausgangsproblem: Ein entfernter Dienst ist ausgefallen oder überlastet. Jeder Aufruf wartet
 bis zum Timeout, blockiert dabei einen Thread und schlägt am Ende doch fehl. Die Aufrufer
 stauen sich, ihre eigenen Ressourcen laufen voll — der Fehler pflanzt sich kaskadierend
 durch das ganze System fort. Zusätzlich hämmern alle weiter auf den kranken Dienst ein und
 verhindern, dass er sich erholt.

 Lösung: Ein Schutzschalter umhüllt den Aufruf und zählt Fehler. Wie eine Haussicherung
 kennt er drei Zustände:

 1. CLOSED (geschlossen): Normalbetrieb. Aufrufe gehen durch, Fehler werden gezählt.
    Erreicht die Zahl der Fehler in Folge eine Schwelle, springt er auf OPEN.

 2. OPEN (offen): Aufrufe werden sofort abgewiesen (fail fast), ohne den Dienst zu
    belasten. Der Aufrufer kann auf einen Fallback ausweichen (Cache, Standardwert,
    Fehlermeldung). Nach einer Wartezeit wechselt der Schalter auf HALF_OPEN.

 3. HALF_OPEN (halb offen): Ein einzelner Probe-Aufruf darf durch. Gelingt er, schließt
    der Schalter wieder; schlägt er fehl, öffnet er erneut für die volle Wartezeit.

 Abgrenzung:

 - Retry: wiederholt einen fehlgeschlagenen Aufruf, weil der Fehler vermutlich
   vorübergehend ist. Der Circuit Breaker tut das Gegenteil — er hört auf zu rufen, weil
   der Fehler vermutlich anhält. Kombiniert gehört der Retry nach außen und darf
   CallNotPermittedException nicht wiederholen.
 - Bulkhead: begrenzt, wie viele Ressourcen ein Aufruf binden kann. Der Circuit Breaker
   begrenzt, wie lange man es überhaupt noch versucht.

 In der Praxis: Resilience4j (Java), Polly (.NET), Service-Mesh-Funktionen (Istio, Envoy).

 Damit das Beispiel ohne Warten läuft, verwendet es eine Uhr, die von Hand vorgestellt wird.
 */
public class CircuitBreakerExample {

  public static void main(String[] args) {
    var clock = new SettableClock(Instant.parse("2026-01-01T12:00:00Z"));
    var breaker = new CircuitBreaker(3, Duration.ofSeconds(30), clock);
    boolean serviceIsDown = true;

    for (int i = 1; i <= 5; i++) {
      callInventory(breaker, serviceIsDown, "Aufruf " + i);
    }

    out.println("... 30 Sekunden später, der Dienst ist wieder da ...");
    clock.advance(Duration.ofSeconds(30));
    serviceIsDown = false;

    callInventory(breaker, serviceIsDown, "Probe");
    callInventory(breaker, serviceIsDown, "Aufruf 6");
  }

  private static void callInventory(CircuitBreaker breaker, boolean serviceIsDown, String label) {
    try {
      String stock = breaker.call(() -> {
        if (serviceIsDown) {
          throw new IllegalStateException("Lagerdienst antwortet nicht");
        }
        return "42 Stück";
      });
      out.printf("%-9s -> %s (Breaker: %s)%n", label, stock, breaker.state());
    } catch (CallNotPermittedException e) {
      out.printf("%-9s -> Fallback: Bestand unbekannt (Breaker: %s)%n", label, breaker.state());
    } catch (IllegalStateException e) {
      out.printf("%-9s -> Fehler: %s (Breaker: %s)%n", label, e.getMessage(), breaker.state());
    }
  }

  /** Eine Uhr, die nur weiterläuft, wenn man sie vorstellt. */
  static final class SettableClock extends Clock {
    private Instant now;

    SettableClock(Instant start) {
      this.now = start;
    }

    void advance(Duration duration) {
      now = now.plus(duration);
    }

    @Override public Instant instant() {
      return now;
    }

    @Override public ZoneId getZone() {
      return ZoneId.of("UTC");
    }

    @Override public Clock withZone(ZoneId zone) {
      return this;
    }
  }
}
