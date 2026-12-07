package io.github.andichrist.microservices.eventDriven;

import java.math.BigDecimal;

/**
 * Die Events, über die die Dienste zusammenarbeiten.
 *
 * <p>Jedes Event trägt die vollständigen Bestelldaten mit sich (Event-Carried State
 * Transfer). Ein Empfänger muss deshalb nicht beim Absender nachfragen, um reagieren zu
 * können — sonst wäre die Entkopplung über Events nur Fassade.
 */
public sealed interface ShopEvent {

  OrderDetails order();

  record OrderDetails(String orderId, String customer, String product, int quantity,
                      BigDecimal amount, String country) { }

  record OrderPlaced(OrderDetails order) implements ShopEvent { }

  record StockReserved(OrderDetails order) implements ShopEvent { }

  record StockUnavailable(OrderDetails order, String reason) implements ShopEvent { }

  record ShipmentScheduled(OrderDetails order) implements ShopEvent { }

  record ShipmentRejected(OrderDetails order, String reason) implements ShopEvent { }

  record PaymentCompleted(OrderDetails order) implements ShopEvent { }

  record PaymentFailed(OrderDetails order, String reason) implements ShopEvent { }

  record OrderApproved(OrderDetails order) implements ShopEvent { }

  record OrderRejected(OrderDetails order, String reason) implements ShopEvent { }
}
