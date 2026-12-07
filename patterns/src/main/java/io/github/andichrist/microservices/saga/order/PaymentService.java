package io.github.andichrist.microservices.saga.order;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

/** Zahlungsdienst: belastet das Kreditlimit des Kunden und erstattet beim Ausgleich. */
public class PaymentService {

  private record Charge(String customer, BigDecimal amount) { }

  private final Map<String, BigDecimal> availableCredit = new HashMap<>();
  private final Map<String, Charge> charges = new HashMap<>();

  public void setCreditLimit(String customer, BigDecimal limit) {
    availableCredit.put(customer, limit);
  }

  public void charge(String orderId, String customer, BigDecimal amount) {
    BigDecimal available = availableCredit(customer);
    if (available.compareTo(amount) < 0) {
      throw new IllegalStateException(
          "Kreditlimit von %s reicht nicht: %s verfügbar, %s benötigt".formatted(customer, available, amount));
    }
    availableCredit.put(customer, available.subtract(amount));
    charges.put(orderId, new Charge(customer, amount));
  }

  /** Idempotent: eine zweite Erstattung derselben Bestellung ändert nichts. */
  public void refund(String orderId) {
    Charge charge = charges.remove(orderId);
    if (charge != null) {
      availableCredit.merge(charge.customer(), charge.amount(), BigDecimal::add);
    }
  }

  public BigDecimal availableCredit(String customer) {
    return availableCredit.getOrDefault(customer, BigDecimal.ZERO);
  }

  public boolean isCharged(String orderId) {
    return charges.containsKey(orderId);
  }
}
