package io.github.andichrist.microservices.serviceDiscovery;

import io.github.andichrist.microservices.serviceDiscovery.ServiceRegistry.ServiceInstance;
import io.github.andichrist.microservices.support.SettableClock;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/*
 Prüft Registry und client-seitigen Load Balancer: Registrierung, Verfall per TTL,
 Heartbeat, Abmeldung und die Verteilung reihum über die jeweils gesunden Instanzen.
 Die Zeit läuft über eine von Hand gestellte Uhr.
 */
class ServiceDiscoveryTest {

  private static final Duration TTL = Duration.ofSeconds(30);

  private static final ServiceInstance LAGER_1 = new ServiceInstance("lager", "lager-1", "10.0.0.11:8080");
  private static final ServiceInstance LAGER_2 = new ServiceInstance("lager", "lager-2", "10.0.0.12:8080");
  private static final ServiceInstance ZAHLUNG_1 = new ServiceInstance("zahlung", "zahlung-1", "10.0.1.11:8080");

  private final SettableClock clock = new SettableClock(Instant.parse("2026-01-01T12:00:00Z"));
  private final ServiceRegistry registry = new ServiceRegistry(TTL, clock);
  private final RoundRobinLoadBalancer loadBalancer = new RoundRobinLoadBalancer(registry);

  @Test
  void registrierte_instanzen_werden_je_dienst_gefunden() {
    registry.register(LAGER_1);
    registry.register(LAGER_2);
    registry.register(ZAHLUNG_1);

    assertEquals(List.of(LAGER_1, LAGER_2), registry.healthyInstances("lager"));
    assertEquals(List.of(ZAHLUNG_1), registry.healthyInstances("zahlung"));
    assertTrue(registry.healthyInstances("versand").isEmpty());
  }

  @Test
  void instanz_ohne_heartbeat_gilt_nach_der_ttl_als_tot() {
    registry.register(LAGER_1);

    clock.advance(TTL.minusMillis(1));
    assertEquals(List.of(LAGER_1), registry.healthyInstances("lager"));

    clock.advance(Duration.ofMillis(1));
    assertTrue(registry.healthyInstances("lager").isEmpty());
  }

  @Test
  void heartbeat_verlaengert_die_lebenszeit() {
    registry.register(LAGER_1);

    clock.advance(Duration.ofSeconds(20));
    registry.heartbeat("lager", "lager-1");
    clock.advance(Duration.ofSeconds(20));

    assertEquals(List.of(LAGER_1), registry.healthyInstances("lager"));
  }

  @Test
  void evict_entfernt_nur_abgelaufene_instanzen_und_danach_ist_ein_heartbeat_zu_spaet() {
    registry.register(LAGER_1);
    clock.advance(Duration.ofSeconds(20));
    registry.register(LAGER_2);
    clock.advance(Duration.ofSeconds(15));

    assertEquals(1, registry.evictExpired());
    assertEquals(List.of(LAGER_2), registry.healthyInstances("lager"));
    assertThrows(IllegalStateException.class, () -> registry.heartbeat("lager", "lager-1"),
        "eine entfernte Instanz muss sich neu registrieren");
  }

  @Test
  void abgemeldete_instanz_wird_sofort_nicht_mehr_herausgegeben() {
    registry.register(LAGER_1);
    registry.register(LAGER_2);

    registry.deregister("lager", "lager-1");

    assertEquals(List.of(LAGER_2), registry.healthyInstances("lager"));
  }

  @Test
  void load_balancer_verteilt_reihum() {
    registry.register(LAGER_1);
    registry.register(LAGER_2);

    assertEquals(List.of("lager-1", "lager-2", "lager-1", "lager-2"), chooseTimes("lager", 4));
  }

  @Test
  void load_balancer_ueberspringt_tote_instanzen() {
    registry.register(LAGER_1);
    registry.register(LAGER_2);
    clock.advance(Duration.ofSeconds(20));
    registry.heartbeat("lager", "lager-2");
    clock.advance(Duration.ofSeconds(15));

    // lager-1 ist abgelaufen, aber noch nicht entfernt — er wird trotzdem nicht gewählt.
    assertEquals(List.of("lager-2", "lager-2"), chooseTimes("lager", 2));
  }

  @Test
  void ohne_gesunde_instanz_meldet_der_load_balancer_einen_fehler() {
    assertThrows(NoInstanceAvailableException.class, () -> loadBalancer.choose("lager"));

    registry.register(LAGER_1);
    clock.advance(TTL);

    assertThrows(NoInstanceAvailableException.class, () -> loadBalancer.choose("lager"));
  }

  private List<String> chooseTimes(String serviceName, int times) {
    return IntStream.range(0, times)
        .mapToObj(_ -> loadBalancer.choose(serviceName).instanceId())
        .toList();
  }
}
