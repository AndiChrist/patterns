package io.github.andichrist.microservices.cqrs;

import java.math.BigDecimal;

/**
 * Befehle an die Schreibseite — im Imperativ, denn sie können abgelehnt werden.
 *
 * <p>Gegenstück zu den Events: Ein Befehl ist eine Bitte ("versende Bestellung"), ein Event
 * ein Fakt ("Bestellung versandt"). Ein Befehl liefert nichts zurück außer Erfolg oder
 * Fehler; wer den neuen Zustand sehen will, fragt die Leseseite.
 */
public sealed interface OrderCommand {

  String orderId();

  record PlaceOrder(String orderId, String customer) implements OrderCommand { }

  record AddItem(String orderId, String product, int quantity, BigDecimal unitPrice)
      implements OrderCommand { }

  record ShipOrder(String orderId) implements OrderCommand { }
}
