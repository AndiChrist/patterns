package io.github.andichrist.messagingPatterns.messageBroker;

/**
 * Die Nachricht, die durch den Broker läuft.
 *
 * <p>Der {@code type} ist der fachliche Schlüssel, anhand dessen der Broker seine
 * Routing-Entscheidung trifft — der Sender adressiert damit <em>keinen</em> Empfänger,
 * sondern beschreibt nur, worum es geht.
 */
public record BrokerMessage(String type, String payload) {}
