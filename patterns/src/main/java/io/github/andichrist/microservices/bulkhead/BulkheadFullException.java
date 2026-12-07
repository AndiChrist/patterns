package io.github.andichrist.microservices.bulkhead;

/** Alle Plätze des Schotts sind belegt: der Aufruf wird abgewiesen, statt zu warten. */
public class BulkheadFullException extends RuntimeException {

  public BulkheadFullException(String bulkheadName) {
    super("Bulkhead '" + bulkheadName + "' ist voll");
  }
}
