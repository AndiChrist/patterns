package io.github.andichrist.microservices.bulkhead;

import java.util.concurrent.Semaphore;
import java.util.function.Supplier;

/**
 * Ein Schott, das die Zahl gleichzeitiger Aufrufe gegen eine Abhängigkeit begrenzt.
 *
 * <p>Diese Variante arbeitet mit einem Semaphor und weist sofort ab, wenn alle Plätze
 * belegt sind (fail fast). Die Alternative ist ein eigener, fest dimensionierter
 * Thread-Pool je Abhängigkeit (thread-pool bulkhead) — dort warten Aufrufe in einer
 * begrenzten Queue.
 */
public class Bulkhead {

  private final String name;
  private final Semaphore permits;

  public Bulkhead(String name, int maxConcurrentCalls) {
    if (maxConcurrentCalls < 1) {
      throw new IllegalArgumentException("maxConcurrentCalls muss >= 1 sein");
    }
    this.name = name;
    this.permits = new Semaphore(maxConcurrentCalls);
  }

  /**
   * Führt den Aufruf aus, wenn ein Platz frei ist.
   *
   * @throws BulkheadFullException wenn alle Plätze belegt sind
   */
  public <T> T call(Supplier<T> operation) {
    if (!permits.tryAcquire()) {
      throw new BulkheadFullException(name);
    }
    try {
      return operation.get();
    } finally {
      permits.release();
    }
  }

  public int availablePermits() {
    return permits.availablePermits();
  }

  public String name() {
    return name;
  }
}
