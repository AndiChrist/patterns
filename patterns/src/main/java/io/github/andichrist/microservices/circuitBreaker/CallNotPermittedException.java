package io.github.andichrist.microservices.circuitBreaker;

import java.time.Instant;

/** Der Breaker ist offen: der Aufruf wird gar nicht erst versucht. */
public class CallNotPermittedException extends RuntimeException {

  public CallNotPermittedException(Instant retryNotBefore) {
    super("Circuit Breaker offen, nächster Versuch frühestens um " + retryNotBefore);
  }
}
