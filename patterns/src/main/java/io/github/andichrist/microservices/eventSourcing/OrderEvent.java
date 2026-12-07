package io.github.andichrist.microservices.eventSourcing;

import java.math.BigDecimal;

/**
 * Die Ereignisse einer Bestellung — die einzige gespeicherte Wahrheit.
 *
 * <p>Events sind unveränderlich und stehen in der Vergangenheitsform: sie beschreiben, was
 * passiert ist, nicht was passieren soll. Ein einmal geschriebenes Event wird nie geändert
 * oder gelöscht; ein Irrtum wird durch ein neues, korrigierendes Event ausgeglichen.
 *
 * <p>{@code sealed} sorgt dafür, dass jeder {@code switch} über die Events vollständig sein
 * muss — kommt ein neuer Event-Typ hinzu, meldet der Compiler jede Stelle, die ihn noch
 * nicht behandelt.
 */
public sealed interface OrderEvent {

  String orderId();

  record OrderPlaced(String orderId, String customer) implements OrderEvent { }

  record ItemAdded(String orderId, String product, int quantity, BigDecimal unitPrice)
      implements OrderEvent { }

  record OrderShipped(String orderId) implements OrderEvent { }
}
