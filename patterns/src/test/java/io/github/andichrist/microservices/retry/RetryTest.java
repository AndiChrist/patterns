package io.github.andichrist.microservices.retry;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/*
 Prüft die Zusagen des Retry-Musters: vorübergehende Fehler werden mit wachsendem Abstand
 wiederholt, fachliche Fehler nicht, und nach der Höchstzahl an Versuchen ist Schluss.

 Der Sleeper ist ein Spy (siehe testing/testDoubles): er wartet nicht, sondern zeichnet
 nur auf, wie lange gewartet worden wäre.
 */
class RetryTest {

  private final List<Duration> waits = new ArrayList<>();
  private final AtomicInteger attempts = new AtomicInteger();

  private final Retry retry = new Retry(
      4, Duration.ofMillis(100), 2, e -> e instanceof UncheckedIOException, waits::add);

  @Test
  void erfolg_beim_ersten_versuch_wartet_nicht() {
    assertEquals("ok", retry.call(() -> succeedAfter(0)));

    assertEquals(1, attempts.get());
    assertTrue(waits.isEmpty());
  }

  @Test
  void voruebergehender_fehler_wird_wiederholt_bis_es_klappt() {
    assertEquals("ok", retry.call(() -> succeedAfter(2)));

    assertEquals(3, attempts.get());
  }

  @Test
  void wartezeit_waechst_exponentiell() {
    assertThrows(UncheckedIOException.class, () -> retry.call(() -> succeedAfter(99)));

    assertEquals(List.of(Duration.ofMillis(100), Duration.ofMillis(200), Duration.ofMillis(400)),
        waits);
  }

  @Test
  void nach_der_hoechstzahl_an_versuchen_kommt_der_letzte_fehler_beim_aufrufer_an() {
    var thrown = assertThrows(UncheckedIOException.class, () -> retry.call(() -> succeedAfter(99)));

    assertEquals(4, attempts.get());
    assertEquals("Versuch 4", thrown.getCause().getMessage());
    assertEquals(1, thrown.getSuppressed().length, "der vorherige Fehler bleibt als suppressed erhalten");
  }

  @Test
  void nicht_wiederholbarer_fehler_wird_sofort_weitergereicht() {
    var businessError = new IllegalArgumentException("Unbekannte Währung");

    var thrown = assertThrows(IllegalArgumentException.class, () -> retry.call(() -> {
      attempts.incrementAndGet();
      throw businessError;
    }));

    assertSame(businessError, thrown);
    assertEquals(1, attempts.get());
    assertTrue(waits.isEmpty());
  }

  @Test
  void ungueltige_konfiguration_wird_abgelehnt() {
    assertThrows(IllegalArgumentException.class,
        () -> new Retry(0, Duration.ZERO, 1, _ -> true, waits::add));
    assertThrows(IllegalArgumentException.class,
        () -> new Retry(3, Duration.ZERO, 0, _ -> true, waits::add));
  }

  /** Ein Dienst, der die ersten {@code failures} Male mit einem Netzwerkfehler scheitert. */
  private String succeedAfter(int failures) {
    int attempt = attempts.incrementAndGet();
    if (attempt <= failures) {
      throw new UncheckedIOException(new IOException("Versuch " + attempt));
    }
    return "ok";
  }
}
