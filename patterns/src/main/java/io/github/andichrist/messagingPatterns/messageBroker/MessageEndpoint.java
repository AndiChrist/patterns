package io.github.andichrist.messagingPatterns.messageBroker;

/**
 * Ein angeschlossenes System (EIP: Message Endpoint).
 *
 * <p>Kennt weder den Sender noch die anderen Empfänger — es kennt nur den Broker,
 * bei dem es sich registriert hat.
 */
@FunctionalInterface
public interface MessageEndpoint {
  void receive(BrokerMessage message);
}
