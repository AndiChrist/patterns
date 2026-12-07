package io.github.andichrist.microservices.bulkhead;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;

import static java.lang.System.out;

/*
 Das Muster "Bulkhead" (Schott) stammt wie der Circuit Breaker aus Michael T. Nygards
 "Release It!". Der Name kommt aus dem Schiffbau: Ein Rumpf ist durch wasserdichte
 Schotten in Abteilungen geteilt. Schlägt ein Leck, läuft nur eine Abteilung voll, und das
 Schiff schwimmt weiter.

 Ausgangsproblem: Eine Anwendung ruft mehrere Dienste über einen gemeinsamen Thread-Pool
 oder Connection-Pool auf. Wird einer dieser Dienste langsam, bleiben immer mehr Threads
 in Aufrufen an ihn hängen, bis der gemeinsame Pool erschöpft ist. Nun scheitern auch die
 Aufrufe an völlig gesunde Dienste — ein unwichtiger Empfehlungsdienst legt den
 Bezahlvorgang lahm.

 Lösung: Jede Abhängigkeit bekommt ihr eigenes, begrenztes Kontingent an Ressourcen.
 Ist das Kontingent erschöpft, werden weitere Aufrufe an genau diese Abhängigkeit
 abgewiesen. Alle anderen Abhängigkeiten arbeiten mit ihren eigenen Kontingenten weiter.

 Varianten:

 1. Semaphor-Bulkhead: zählt gleichzeitige Aufrufe, läuft im Thread des Aufrufers.
    Leichtgewichtig; so in diesem Beispiel.
 2. Thread-Pool-Bulkhead: eigener Thread-Pool je Abhängigkeit, Aufrufe laufen asynchron.
    Erlaubt zusätzlich Timeouts, kostet aber Threads.
 3. Grob: getrennte Instanzen oder Deployments je Kundengruppe oder Funktion.

 Abgrenzung: Der Circuit Breaker reagiert auf Fehler, der Bulkhead auf Auslastung. Ein
 langsamer, aber nicht fehlschlagender Dienst öffnet keinen Circuit Breaker — der
 Bulkhead fängt genau diesen Fall ab.

 In der Praxis: Resilience4j Bulkhead/ThreadPoolBulkhead, Polly Bulkhead, getrennte
 Connection-Pools.
 */
public class BulkheadExample {

  public static void main(String[] args) throws InterruptedException {
    var recommendations = new Bulkhead("Empfehlungen", 2);
    var payments = new Bulkhead("Zahlungen", 5);

    // Der Empfehlungsdienst hängt: zwei Aufrufe belegen das ganze Kontingent.
    var serviceHangs = new CountDownLatch(1);
    var bothStarted = new CountDownLatch(2);

    try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
      for (int i = 0; i < 2; i++) {
        executor.submit(() -> recommendations.call(() -> {
          bothStarted.countDown();
          await(serviceHangs);
          return "Empfehlungen";
        }));
      }
      bothStarted.await();

      try {
        recommendations.call(() -> "Empfehlungen");
      } catch (BulkheadFullException e) {
        out.println("Abgewiesen: " + e.getMessage() + " -> Seite ohne Empfehlungen anzeigen");
      }

      // Der Bezahlvorgang hat sein eigenes Schott und ist nicht betroffen.
      out.println("Bezahlung: " + payments.call(() -> "Zahlung über 49,90 EUR bestätigt"));

      serviceHangs.countDown();
    }

    out.printf("Freie Plätze Empfehlungen: %d%n", recommendations.availablePermits());
  }

  private static void await(CountDownLatch latch) {
    try {
      latch.await();
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(e);
    }
  }
}
