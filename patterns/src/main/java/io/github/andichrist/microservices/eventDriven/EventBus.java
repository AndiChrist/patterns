package io.github.andichrist.microservices.eventDriven;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;

/**
 * Ein typisierter Event-Bus mit Warteschlange.
 *
 * <p>{@link #publish} stellt nicht zu, sondern reiht nur ein — der Sender wartet nicht auf
 * die Empfänger und erfährt nichts über sie. Zugestellt wird erst mit {@link #dispatchAll()},
 * in Veröffentlichungsreihenfolge (FIFO), auch für Events, die während der Zustellung neu
 * veröffentlicht werden. So verhält sich das Beispiel wie ein asynchroner Broker und bleibt
 * trotzdem deterministisch: Wann zugestellt wird, entscheidet der Aufrufer, nicht ein
 * Thread-Scheduler.
 *
 * <p>Wirft ein Empfänger, landet das Event mit dem Fehler im Dead Letter Channel; die übrigen
 * Empfänger bekommen es trotzdem. Ein echter Broker würde die Zustellung vorher wiederholen.
 *
 * <p>Nicht thread-sicher — gedacht für die Ausführung in einem Thread.
 *
 * @param <E> gemeinsamer Obertyp aller Events auf diesem Bus
 */
public class EventBus<E> {

  /** Ein Event, das ein Empfänger nicht verarbeiten konnte. */
  public record DeadLetter<E>(E event, RuntimeException error) { }

  private record Subscription<E>(Class<? extends E> type, Consumer<E> handler) { }

  private final List<Subscription<E>> subscriptions = new ArrayList<>();
  private final Deque<E> pending = new ArrayDeque<>();
  private final List<E> published = new ArrayList<>();
  private final List<DeadLetter<E>> deadLetters = new ArrayList<>();

  /** Abonniert alle Events vom Typ {@code type}, einschließlich seiner Untertypen. */
  public <T extends E> void subscribe(Class<T> type, Consumer<? super T> handler) {
    subscriptions.add(new Subscription<>(type, event -> handler.accept(type.cast(event))));
  }

  public void publish(E event) {
    pending.add(event);
    published.add(event);
  }

  /**
   * Stellt zu, bis die Warteschlange leer ist.
   *
   * @return Anzahl der zugestellten Events
   */
  public int dispatchAll() {
    int dispatched = 0;
    while (!pending.isEmpty()) {
      deliver(pending.poll());
      dispatched++;
    }
    return dispatched;
  }

  private void deliver(E event) {
    for (Subscription<E> subscription : List.copyOf(subscriptions)) {
      if (subscription.type().isInstance(event)) {
        try {
          subscription.handler().accept(event);
        } catch (RuntimeException e) {
          deadLetters.add(new DeadLetter<>(event, e));
        }
      }
    }
  }

  public boolean hasPending() {
    return !pending.isEmpty();
  }

  /** Alle jemals veröffentlichten Events — zum Nachvollziehen des Ablaufs. */
  public List<E> publishedEvents() {
    return List.copyOf(published);
  }

  public List<DeadLetter<E>> deadLetters() {
    return List.copyOf(deadLetters);
  }
}
