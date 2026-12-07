package io.github.andichrist.microservices.eventSourcing;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Ein Event Store im Arbeitsspeicher: nur anhängen, nie ändern (append-only).
 *
 * <p>Jedes Aggregat hat seinen eigenen Strom (stream), adressiert über seine ID. Die Version
 * eines Stroms ist die Anzahl seiner Events. Beim Anhängen gibt der Aufrufer an, welche
 * Version er gelesen hat ({@code expectedVersion}). Hat inzwischen jemand anderes
 * angehängt, wird abgelehnt — optimistische Nebenläufigkeitskontrolle, ganz ohne Sperren
 * über die Bedenkzeit des Aufrufers hinweg.
 *
 * <p>Abonnenten bekommen jedes neue Event in Schreibreihenfolge. Hier geschieht das
 * synchron im selben Aufruf; in einem verteilten System wird asynchron zugestellt (z. B.
 * über einen Message Broker und das Transactional-Outbox-Muster), und die Leseseite ist dann
 * nur noch letztlich konsistent (eventually consistent).
 *
 * @param <E> Typ der Events
 */
public class EventStore<E> {

  private final Map<String, List<E>> streams = new LinkedHashMap<>();
  private final List<E> log = new ArrayList<>();
  private final List<Consumer<? super E>> subscribers = new ArrayList<>();

  /** Alle Events eines Stroms in Schreibreihenfolge; leer, wenn es den Strom nicht gibt. */
  public synchronized List<E> load(String streamId) {
    return List.copyOf(streams.getOrDefault(streamId, List.of()));
  }

  /**
   * Hängt Events an einen Strom an.
   *
   * @param expectedVersion die Version, auf der die Entscheidung beruht; 0 für einen neuen Strom
   * @throws ConcurrencyException wenn der Strom inzwischen eine andere Version hat
   */
  public synchronized void append(String streamId, long expectedVersion, List<? extends E> events) {
    List<E> stream = streams.computeIfAbsent(streamId, _ -> new ArrayList<>());
    if (stream.size() != expectedVersion) {
      throw new ConcurrencyException(streamId, expectedVersion, stream.size());
    }
    stream.addAll(events);
    log.addAll(events);
    for (E event : events) {
      subscribers.forEach(subscriber -> subscriber.accept(event));
    }
  }

  /** Meldet einen Abonnenten an, der ab jetzt jedes neue Event bekommt. */
  public synchronized void subscribe(Consumer<? super E> subscriber) {
    subscribers.add(subscriber);
  }

  /** Alle Events über alle Ströme in globaler Schreibreihenfolge — zum Neuaufbau von Lesemodellen. */
  public synchronized List<E> allEvents() {
    return List.copyOf(log);
  }
}
