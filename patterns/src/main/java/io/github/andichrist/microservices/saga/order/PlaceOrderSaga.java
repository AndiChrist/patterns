package io.github.andichrist.microservices.saga.order;

import io.github.andichrist.microservices.saga.Saga;
import io.github.andichrist.microservices.saga.SagaResult;
import io.github.andichrist.microservices.saga.SagaStep;

import java.math.BigDecimal;
import java.util.List;

/**
 * Die Saga "Bestellung aufgeben" über vier Dienste.
 *
 * <p>Die Reihenfolge ist eine Designentscheidung: Erst die Schritte, die leicht scheitern
 * und leicht auszugleichen sind (reservieren, Versand planen), dann die Belastung der
 * Zahlung als Punkt ohne Wiederkehr (pivot transaction), zuletzt die Freigabe, die nicht
 * mehr scheitern kann. So muss eine Zahlung nur selten erstattet werden.
 */
public class PlaceOrderSaga {

  /** Was die Saga für ihren Lauf braucht. */
  public record OrderData(String orderId, String customer, String product, int quantity,
                          BigDecimal amount, String country) { }

  private final Saga<OrderData> saga;

  public PlaceOrderSaga(OrderService orders, InventoryService inventory,
                        ShippingService shipping, PaymentService payments) {
    this.saga = new Saga<>(List.of(
        new SagaStep<>("Bestellung anlegen",
            d -> orders.create(d.orderId()),
            d -> orders.reject(d.orderId())),
        new SagaStep<>("Ware reservieren",
            d -> inventory.reserve(d.orderId(), d.product(), d.quantity()),
            d -> inventory.release(d.orderId())),
        new SagaStep<>("Versand planen",
            d -> shipping.schedule(d.orderId(), d.country()),
            d -> shipping.cancel(d.orderId())),
        new SagaStep<>("Zahlung belasten",
            d -> payments.charge(d.orderId(), d.customer(), d.amount()),
            d -> payments.refund(d.orderId())),
        SagaStep.withoutCompensation("Bestellung freigeben",
            d -> orders.approve(d.orderId()))));
  }

  public SagaResult execute(OrderData data) {
    return saga.execute(data);
  }
}
