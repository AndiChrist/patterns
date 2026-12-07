package io.github.andichrist.microservices.bulkhead;

import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/*
 Prüft die Zusagen des Bulkhead-Musters: ein volles Schott weist ab, andere Schotten
 bleiben davon unberührt, und belegte Plätze werden zuverlässig wieder frei.

 Nebenläufigkeit ohne Timing-Glück: Die Tests warten nicht "lange genug", sondern auf
 einen beobachtbaren Zustand (Latch "alle Aufrufe sind drin"). Das Timeout an await()
 ist nur ein Schutz gegen ein Hängenbleiben, kein Teil der Logik.
 */
class BulkheadTest {

  private static final long GUARD_SECONDS = 5;

  @Test
  void volles_schott_weist_weitere_aufrufe_ab_und_anderes_schott_arbeitet_weiter() throws Exception {
    var recommendations = new Bulkhead("Empfehlungen", 2);
    var payments = new Bulkhead("Zahlungen", 2);

    var release = new CountDownLatch(1);
    var allInside = new CountDownLatch(2);

    try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
      for (int i = 0; i < 2; i++) {
        executor.submit(() -> recommendations.call(() -> {
          allInside.countDown();
          await(release);
          return null;
        }));
      }
      assertTrue(allInside.await(GUARD_SECONDS, TimeUnit.SECONDS), "Aufrufe kamen nicht an");

      assertEquals(0, recommendations.availablePermits());
      assertThrows(BulkheadFullException.class, () -> recommendations.call(() -> "zu viel"));
      assertEquals("bezahlt", payments.call(() -> "bezahlt"));

      release.countDown();
    }

    assertEquals(2, recommendations.availablePermits(), "nach Abschluss sind alle Plätze frei");
  }

  @Test
  void platz_wird_auch_bei_einer_exception_wieder_frei() {
    var bulkhead = new Bulkhead("Lager", 1);

    assertThrows(IllegalStateException.class, () -> bulkhead.call(() -> {
      throw new IllegalStateException("Lagerdienst kaputt");
    }));

    assertEquals(1, bulkhead.availablePermits());
    assertEquals("ok", bulkhead.call(() -> "ok"));
  }

  @Test
  void ungueltige_groesse_wird_abgelehnt() {
    assertThrows(IllegalArgumentException.class, () -> new Bulkhead("leer", 0));
  }

  private static void await(CountDownLatch latch) {
    try {
      assertTrue(latch.await(GUARD_SECONDS, TimeUnit.SECONDS), "Latch wurde nie geöffnet");
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(e);
    }
  }
}
