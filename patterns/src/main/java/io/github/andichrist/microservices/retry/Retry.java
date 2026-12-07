package io.github.andichrist.microservices.retry;

import java.time.Duration;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Wiederholt einen fehlgeschlagenen Aufruf mit exponentiellem Backoff.
 *
 * <p>Gewartet wird über einen injizierten {@link Sleeper}. In Produktion ist das
 * {@link Sleeper#threadSleep()}, im Test ein Spy, der die Wartezeiten nur aufzeichnet —
 * der Test läuft dadurch in Millisekunden und ohne Timing-Glück.
 *
 * <p>Bewusst weggelassen ist Jitter (zufällige Streuung der Wartezeit). In Produktion
 * gehört er dazu, damit nicht alle Clients im selben Takt erneut anfragen
 * ("thundering herd"); hier würde er das Beispiel nichtdeterministisch machen.
 */
public class Retry {

  private final int maxAttempts;
  private final Duration initialDelay;
  private final int backoffMultiplier;
  private final Predicate<RuntimeException> isRetryable;
  private final Sleeper sleeper;

  /**
   * @param maxAttempts       Anzahl Versuche insgesamt, einschließlich des ersten
   * @param initialDelay      Wartezeit vor der ersten Wiederholung
   * @param backoffMultiplier Faktor, um den jede weitere Wartezeit wächst (1 = konstant)
   * @param isRetryable       nur solche Fehler werden wiederholt; alle anderen sofort weitergereicht
   * @param sleeper           wie gewartet wird
   */
  public Retry(int maxAttempts, Duration initialDelay, int backoffMultiplier,
               Predicate<RuntimeException> isRetryable, Sleeper sleeper) {
    if (maxAttempts < 1) {
      throw new IllegalArgumentException("maxAttempts muss >= 1 sein");
    }
    if (backoffMultiplier < 1) {
      throw new IllegalArgumentException("backoffMultiplier muss >= 1 sein");
    }
    this.maxAttempts = maxAttempts;
    this.initialDelay = initialDelay;
    this.backoffMultiplier = backoffMultiplier;
    this.isRetryable = isRetryable;
    this.sleeper = sleeper;
  }

  /**
   * Führt den Aufruf aus und wiederholt ihn bei wiederholbaren Fehlern.
   *
   * @throws RuntimeException der letzte Fehler, wenn alle Versuche scheitern; die
   *     früheren Fehler hängen als {@code suppressed} daran
   */
  public <T> T call(Supplier<T> operation) {
    Duration delay = initialDelay;
    RuntimeException previous = null;

    for (int attempt = 1; ; attempt++) {
      try {
        return operation.get();
      } catch (RuntimeException e) {
        if (previous != null) {
          e.addSuppressed(previous);
        }
        if (attempt >= maxAttempts || !isRetryable.test(e)) {
          throw e;
        }
        previous = e;
        sleeper.sleep(delay);
        delay = delay.multipliedBy(backoffMultiplier);
      }
    }
  }

  /** Abstraktion über das Warten, damit Tests nicht wirklich warten müssen. */
  @FunctionalInterface
  public interface Sleeper {

    void sleep(Duration duration);

    static Sleeper threadSleep() {
      return duration -> {
        try {
          Thread.sleep(duration);
        } catch (InterruptedException e) {
          Thread.currentThread().interrupt();
          throw new IllegalStateException("Warten vor erneutem Versuch unterbrochen", e);
        }
      };
    }
  }
}
