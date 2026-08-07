package io.github.andichrist.messagingPatterns.messageBroker;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Die zentrale Vermittlungsstelle (Hub).
 *
 * <p>Der Broker hält als einziger die Routing-Tabelle. Sender rufen nur
 * {@link #publish(BrokerMessage)} auf und wissen nicht, wer die Nachricht bekommt;
 * Empfänger registrieren sich und wissen nicht, wer sie geschickt hat. Ein neuer
 * Empfänger ändert deshalb keine Zeile Sender-Code.
 *
 * <p>Nachrichten ohne passenden Empfänger verschwinden nicht stillschweigend, sondern
 * gehen an den Dead Letter Channel — ebenfalls ein Muster aus den Enterprise Integration
 * Patterns.
 */
public class MessageBroker {

  /** LinkedHashMap + ArrayList: die Zustellreihenfolge bleibt reproduzierbar. */
  private final Map<String, List<MessageEndpoint>> routingTable = new LinkedHashMap<>();

  private MessageEndpoint deadLetterChannel = _ -> { };

  /** Hängt einen Empfänger an den Kanal {@code messageType}. */
  public void register(String messageType, MessageEndpoint endpoint) {
    routingTable.computeIfAbsent(messageType, _ -> new ArrayList<>()).add(endpoint);
  }

  public void setDeadLetterChannel(MessageEndpoint deadLetterChannel) {
    this.deadLetterChannel = deadLetterChannel;
  }

  /**
   * Stellt die Nachricht allen für ihren Typ registrierten Empfängern zu.
   *
   * @return Anzahl der Zustellungen; 0 bedeutet, dass die Nachricht an den
   *     Dead Letter Channel gegangen ist
   */
  public int publish(BrokerMessage message) {
    List<MessageEndpoint> endpoints = routingTable.getOrDefault(message.type(), List.of());

    if (endpoints.isEmpty()) {
      deadLetterChannel.receive(message);
      return 0;
    }

    endpoints.forEach(endpoint -> endpoint.receive(message));
    return endpoints.size();
  }
}
