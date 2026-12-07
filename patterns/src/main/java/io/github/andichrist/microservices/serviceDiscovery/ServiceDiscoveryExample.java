package io.github.andichrist.microservices.serviceDiscovery;

import io.github.andichrist.microservices.serviceDiscovery.ServiceRegistry.ServiceInstance;
import io.github.andichrist.microservices.support.SettableClock;

import java.time.Duration;
import java.time.Instant;

import static java.lang.System.out;

/*
 Das Muster "Service Discovery" beantwortet die Frage: Wie findet ein Dienst die Adresse
 eines anderen, wenn sich diese Adressen ständig ändern?

 Ausgangsproblem: In einer Cloud- oder Container-Umgebung starten und stoppen Instanzen
 laufend — durch Skalierung, Deployments, Ausfälle. Ihre IP-Adressen und Ports werden
 dynamisch vergeben. Fest konfigurierte Adressen veralten sofort.

 Lösung: Ein Dienstverzeichnis (Service Registry) als zentrale Stelle.

 1. Registrierung: Eine Instanz meldet sich beim Start mit Namen und Adresse an
    (self-registration) — oder eine dritte Stelle tut das für sie (third-party
    registration, z. B. die Container-Plattform).
 2. Gesundheit: Die Registry muss tote Instanzen erkennen. Hier über Heartbeats mit TTL;
    alternativ fragt die Registry selbst Health-Endpunkte ab.
 3. Abfrage, in zwei Varianten:
    - Client-seitig (dieses Beispiel): Der Aufrufer fragt die Registry und wählt selbst
      eine Instanz (Load Balancing im Client). Wenig Infrastruktur, aber Discovery-Logik
      in jedem Client. Beispiele: Netflix Eureka + Ribbon, Spring Cloud LoadBalancer.
    - Server-seitig: Der Aufrufer spricht einen Router oder Load Balancer an, der die
      Registry fragt. Clients bleiben einfach. Beispiele: AWS ELB, Kubernetes Services
      (DNS + kube-proxy), ein API Gateway.

 Die Registry ist selbst ein kritischer Dienst und muss hochverfügbar sein (Consul, etcd,
 ZooKeeper, Eureka laufen deshalb im Cluster). Clients cachen die Instanzliste, damit ein
 kurzer Ausfall der Registry nicht alles lahmlegt.

 Abgrenzung zum Service Locator (Paket other/serviceLocator): Der Service Locator findet
 Objekte innerhalb eines Prozesses; Service Discovery findet Netzwerkadressen über
 Prozess- und Rechnergrenzen hinweg.
 */
public class ServiceDiscoveryExample {

  public static void main(String[] args) {
    var clock = new SettableClock(Instant.parse("2026-01-01T12:00:00Z"));
    var registry = new ServiceRegistry(Duration.ofSeconds(30), clock);
    var loadBalancer = new RoundRobinLoadBalancer(registry);

    registry.register(new ServiceInstance("lager", "lager-1", "10.0.0.11:8080"));
    registry.register(new ServiceInstance("lager", "lager-2", "10.0.0.12:8080"));
    registry.register(new ServiceInstance("lager", "lager-3", "10.0.0.13:8080"));

    out.println("Drei Instanzen, reihum verteilt:");
    callLager(loadBalancer, 4);

    out.println("20 s später: lager-1 und lager-3 melden sich, lager-2 ist abgestürzt.");
    clock.advance(Duration.ofSeconds(20));
    registry.heartbeat("lager", "lager-1");
    registry.heartbeat("lager", "lager-3");

    clock.advance(Duration.ofSeconds(15));
    out.printf("Nach Ablauf der TTL entfernt: %d Instanz(en)%n", registry.evictExpired());
    callLager(loadBalancer, 3);

    out.println("Hochskaliert: lager-4 kommt hinzu, lager-1 fährt geordnet herunter.");
    registry.register(new ServiceInstance("lager", "lager-4", "10.0.0.14:8080"));
    registry.deregister("lager", "lager-1");
    callLager(loadBalancer, 2);
  }

  private static void callLager(RoundRobinLoadBalancer loadBalancer, int times) {
    for (int i = 0; i < times; i++) {
      ServiceInstance instance = loadBalancer.choose("lager");
      out.printf("  GET http://%s/bestand -> %s%n", instance.address(), instance.instanceId());
    }
  }
}
