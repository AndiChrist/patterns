package io.github.andichrist.microservices.serviceDiscovery;

/** Für den gesuchten Dienst ist gerade keine gesunde Instanz registriert. */
public class NoInstanceAvailableException extends RuntimeException {

  public NoInstanceAvailableException(String serviceName) {
    super("Keine Instanz von '" + serviceName + "' verfügbar");
  }
}
