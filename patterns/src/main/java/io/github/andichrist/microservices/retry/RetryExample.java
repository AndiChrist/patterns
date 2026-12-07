package io.github.andichrist.microservices.retry;

import java.io.UncheckedIOException;
import java.io.IOException;
import java.time.Duration;

import static java.lang.System.out;

/*
 Das Muster "Retry" (Wiederholung) behandelt vorübergehende Fehler (transient faults):
 ein kurzer Netzwerk-Schluckauf, ein Verbindungsabbruch, ein Dienst, der gerade neu startet,
 ein "503 Service Unavailable" oder "429 Too Many Requests". Solche Fehler verschwinden oft
 von selbst — ein zweiter Versuch kurz danach gelingt.

 Lösung: Den Aufruf in eine Schleife hüllen, die bei bestimmten Fehlern nach einer Wartezeit
 erneut versucht. Die Stellschrauben:

 1. Höchstzahl der Versuche: Irgendwann ist Schluss, der Fehler geht an den Aufrufer.

 2. Backoff: Die Wartezeit wächst mit jedem Versuch (exponentiell, z. B. 100 ms, 200 ms,
    400 ms). Ein angeschlagener Dienst bekommt so Luft, statt mit Wiederholungen
    überschüttet zu werden.

 3. Jitter: Eine zufällige Streuung der Wartezeit verhindert, dass tausende Clients im
    Gleichtakt wiederholen ("thundering herd").

 4. Welche Fehler: Nur vorübergehende Fehler werden wiederholt. Ein "400 Bad Request" oder
    ein Validierungsfehler wird beim zweiten Mal nicht besser.

 Voraussetzung: Die Operation muss idempotent sein. Wird eine Zahlung nach einem Timeout
 wiederholt, obwohl der erste Aufruf beim Empfänger doch angekommen ist, wird doppelt
 gebucht. Abhilfe: Idempotency-Keys, mit denen der Empfänger Duplikate erkennt.

 Abgrenzung: Retry setzt auf "gleich klappt es wieder", Circuit Breaker auf "das wird so
 schnell nichts". Kombiniert liegt der Retry außen um den Circuit Breaker, und ein vom
 Breaker abgewiesener Aufruf wird nicht wiederholt.

 In der Praxis: Resilience4j Retry, Spring Retry, Polly (.NET).
 */
public class RetryExample {

  public static void main(String[] args) {
    var retry = new Retry(
        4,
        Duration.ofMillis(100),
        2,
        e -> e instanceof UncheckedIOException,
        duration -> out.printf("    warte %d ms ...%n", duration.toMillis()));

    // Ein Dienst, der die ersten beiden Male mit einem Netzwerkfehler scheitert.
    var calls = new int[] {0};
    String answer = retry.call(() -> {
      calls[0]++;
      out.printf("  Versuch %d%n", calls[0]);
      if (calls[0] <= 2) {
        throw new UncheckedIOException(new IOException("Verbindung zurückgesetzt"));
      }
      return "Wechselkurs EUR/USD: 1,08";
    });
    out.println("Ergebnis: " + answer);

    // Ein fachlicher Fehler wird nicht wiederholt.
    try {
      retry.call(() -> {
        out.println("  Versuch 1");
        throw new IllegalArgumentException("Unbekannte Währung XYZ");
      });
    } catch (IllegalArgumentException e) {
      out.println("Sofort aufgegeben: " + e.getMessage());
    }
  }
}
