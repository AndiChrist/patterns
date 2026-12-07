package io.github.andichrist.microservices.eventSourcing;

/** Jemand hat den Strom verändert, seit der Aufrufer ihn gelesen hat. */
public class ConcurrencyException extends RuntimeException {

  public ConcurrencyException(String streamId, long expectedVersion, long actualVersion) {
    super("Strom '%s': erwartet Version %d, tatsächlich %d"
        .formatted(streamId, expectedVersion, actualVersion));
  }
}
