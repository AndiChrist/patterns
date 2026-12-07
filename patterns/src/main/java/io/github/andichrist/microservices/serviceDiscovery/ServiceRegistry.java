package io.github.andichrist.microservices.serviceDiscovery;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Das Verzeichnis der laufenden Dienstinstanzen.
 *
 * <p>Instanzen melden sich selbst an (self-registration) und müssen sich danach regelmäßig
 * per Heartbeat zurückmelden. Bleibt der Heartbeat länger als die TTL aus, gilt die Instanz
 * als tot: Sie wird nicht mehr herausgegeben und beim nächsten {@link #evictExpired()}
 * entfernt. So verschwinden auch Instanzen, die abgestürzt sind, ohne sich abzumelden.
 *
 * <p>Die Zeit kommt aus einer injizierten {@link Clock}, damit sich Ablauf und Verfall ohne
 * Warten testen lassen.
 */
public class ServiceRegistry {

  /** Eine erreichbare Instanz eines Dienstes. */
  public record ServiceInstance(String serviceName, String instanceId, String address) { }

  private record Registration(ServiceInstance instance, Instant lastHeartbeat) { }

  private final Duration ttl;
  private final Clock clock;
  private final Map<String, Map<String, Registration>> services = new LinkedHashMap<>();

  public ServiceRegistry(Duration ttl, Clock clock) {
    this.ttl = ttl;
    this.clock = clock;
  }

  /** Meldet eine Instanz an oder erneuert eine bestehende Anmeldung. */
  public synchronized void register(ServiceInstance instance) {
    services.computeIfAbsent(instance.serviceName(), _ -> new LinkedHashMap<>())
        .put(instance.instanceId(), new Registration(instance, clock.instant()));
  }

  /**
   * Bestätigt, dass die Instanz noch lebt.
   *
   * @throws IllegalStateException wenn die Instanz unbekannt ist, etwa weil sie schon
   *     entfernt wurde — sie muss sich dann neu registrieren
   */
  public synchronized void heartbeat(String serviceName, String instanceId) {
    Map<String, Registration> instances = services.get(serviceName);
    Registration registration = instances == null ? null : instances.get(instanceId);
    if (registration == null) {
      throw new IllegalStateException("Unbekannte Instanz %s/%s".formatted(serviceName, instanceId));
    }
    instances.put(instanceId, new Registration(registration.instance(), clock.instant()));
  }

  /** Geordnetes Abmelden, z. B. beim Herunterfahren. */
  public synchronized void deregister(String serviceName, String instanceId) {
    Map<String, Registration> instances = services.get(serviceName);
    if (instances != null) {
      instances.remove(instanceId);
    }
  }

  /** Alle Instanzen eines Dienstes, deren letzter Heartbeat innerhalb der TTL liegt. */
  public synchronized List<ServiceInstance> healthyInstances(String serviceName) {
    return services.getOrDefault(serviceName, Map.of()).values().stream()
        .filter(this::isAlive)
        .map(Registration::instance)
        .toList();
  }

  /**
   * Entfernt alle Instanzen mit abgelaufenem Heartbeat.
   *
   * @return Anzahl der entfernten Instanzen
   */
  public synchronized int evictExpired() {
    int evicted = 0;
    for (Map<String, Registration> instances : services.values()) {
      int before = instances.size();
      instances.values().removeIf(registration -> !isAlive(registration));
      evicted += before - instances.size();
    }
    return evicted;
  }

  private boolean isAlive(Registration registration) {
    return clock.instant().isBefore(registration.lastHeartbeat().plus(ttl));
  }
}
