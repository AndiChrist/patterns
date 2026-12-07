package io.github.andichrist.microservices.circuitBreaker;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.function.Supplier;

/**
 * Ein Circuit Breaker als Zustandsautomat mit drei Zuständen.
 *
 * <pre>
 *            Fehlerschwelle erreicht
 *   CLOSED ───────────────────────────▶ OPEN
 *     ▲                                  │
 *     │ Probe erfolgreich                │ Wartezeit abgelaufen
 *     │                                  ▼
 *     └──────────────────────────── HALF_OPEN
 *                Probe fehlgeschlagen ──▶ OPEN
 * </pre>
 *
 * <p>Die Zeit kommt aus einer injizierten {@link Clock}. Dadurch lässt sich das Verhalten
 * ohne {@code Thread.sleep} testen: der Test stellt die Uhr einfach vor.
 *
 * <p>Die Zustandsübergänge sind synchronisiert, der eigentliche Aufruf läuft aber außerhalb
 * der Sperre — sonst würde der Breaker alle Aufrufe serialisieren.
 */
public class CircuitBreaker {

  public enum State { CLOSED, OPEN, HALF_OPEN }

  private final int failureThreshold;
  private final Duration openDuration;
  private final Clock clock;

  private State state = State.CLOSED;
  private int consecutiveFailures;
  private Instant openedAt;

  /**
   * @param failureThreshold so viele Fehler in Folge öffnen den Breaker
   * @param openDuration     so lange bleibt der Breaker offen, bevor er eine Probe zulässt
   * @param clock            Zeitquelle; in Produktion {@code Clock.systemUTC()}
   */
  public CircuitBreaker(int failureThreshold, Duration openDuration, Clock clock) {
    if (failureThreshold < 1) {
      throw new IllegalArgumentException("failureThreshold muss >= 1 sein");
    }
    this.failureThreshold = failureThreshold;
    this.openDuration = openDuration;
    this.clock = clock;
  }

  /**
   * Führt den Aufruf aus, sofern der Breaker es zulässt.
   *
   * @throws CallNotPermittedException wenn der Breaker offen ist (fail fast)
   */
  public <T> T call(Supplier<T> operation) {
    acquirePermission();
    try {
      T result = operation.get();
      onSuccess();
      return result;
    } catch (RuntimeException e) {
      onFailure();
      throw e;
    }
  }

  public synchronized State state() {
    return state;
  }

  private synchronized void acquirePermission() {
    switch (state) {
      case CLOSED -> { }
      case OPEN -> {
        if (clock.instant().isBefore(openedAt.plus(openDuration))) {
          throw new CallNotPermittedException(openedAt.plus(openDuration));
        }
        // Wartezeit abgelaufen: genau ein Probe-Aufruf darf durch.
        state = State.HALF_OPEN;
      }
      // Eine Probe läuft bereits — alle anderen werden abgewiesen, bis sie entschieden ist.
      case HALF_OPEN -> throw new CallNotPermittedException(clock.instant());
    }
  }

  private synchronized void onSuccess() {
    consecutiveFailures = 0;
    state = State.CLOSED;
  }

  private synchronized void onFailure() {
    consecutiveFailures++;
    if (state == State.HALF_OPEN || consecutiveFailures >= failureThreshold) {
      state = State.OPEN;
      openedAt = clock.instant();
    }
  }
}
