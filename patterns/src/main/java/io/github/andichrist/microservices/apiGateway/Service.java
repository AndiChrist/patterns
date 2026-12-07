package io.github.andichrist.microservices.apiGateway;

/**
 * Ein Backend-Dienst hinter dem Gateway. In der Realität ein HTTP-Aufruf über das Netz,
 * hier ein Methodenaufruf im selben Prozess.
 */
@FunctionalInterface
public interface Service {
  Response handle(Request request);
}
