package io.github.andichrist.microservices.saga;

import java.util.function.Consumer;

/**
 * Ein Schritt einer Saga: eine lokale Transaktion in genau einem Dienst und die
 * Ausgleichsaktion (compensating transaction), die ihre Wirkung fachlich zurücknimmt.
 *
 * <p>Die Ausgleichsaktion ist kein technisches Rollback, sondern eine eigene fachliche
 * Operation: aus "Zahlung belasten" wird "Zahlung erstatten", nicht "Buchung löschen".
 * Sie wird nur für Schritte ausgeführt, die erfolgreich abgeschlossen wurden — ein
 * fehlschlagender Schritt muss in sich atomar sein und darf nichts hinterlassen.
 *
 * @param <D> die Daten, mit denen die Saga arbeitet
 */
public record SagaStep<D>(String name, Consumer<D> action, Consumer<D> compensation) {

  /**
   * Ein Schritt ohne Ausgleich — für Schritte nach dem Punkt ohne Wiederkehr, die nur
   * noch gelingen dürfen (retriable), oder für den letzten Schritt, nach dem nichts mehr
   * scheitern kann.
   */
  public static <D> SagaStep<D> withoutCompensation(String name, Consumer<D> action) {
    return new SagaStep<>(name, action, _ -> { });
  }
}
