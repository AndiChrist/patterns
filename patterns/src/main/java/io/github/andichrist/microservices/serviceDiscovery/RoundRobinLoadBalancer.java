package io.github.andichrist.microservices.serviceDiscovery;

import io.github.andichrist.microservices.serviceDiscovery.ServiceRegistry.ServiceInstance;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Client-seitige Discovery: Der Aufrufer fragt die Registry selbst und wählt eine Instanz.
 *
 * <p>Gewählt wird reihum (round robin) über die gerade gesunden Instanzen. Fällt eine
 * Instanz weg oder kommt eine hinzu, wirkt sich das beim nächsten Aufruf aus — der
 * Aufrufer hat keine Adressen fest verdrahtet.
 */
public class RoundRobinLoadBalancer {

  private final ServiceRegistry registry;
  private final Map<String, Integer> nextIndex = new HashMap<>();

  public RoundRobinLoadBalancer(ServiceRegistry registry) {
    this.registry = registry;
  }

  /**
   * @throws NoInstanceAvailableException wenn der Dienst keine gesunde Instanz hat
   */
  public synchronized ServiceInstance choose(String serviceName) {
    List<ServiceInstance> instances = registry.healthyInstances(serviceName);
    if (instances.isEmpty()) {
      throw new NoInstanceAvailableException(serviceName);
    }
    int index = nextIndex.getOrDefault(serviceName, 0);
    nextIndex.put(serviceName, (index + 1) % instances.size());
    return instances.get(index % instances.size());
  }
}
