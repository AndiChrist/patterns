package io.github.andichrist.microservices.stranglerFig;

import java.math.BigDecimal;

/**
 * Die Schnittstelle, die Aufrufer sehen — und die einzige, die sie je sehen werden.
 *
 * <p>Altsystem, neues System und Fassade implementieren sie alle. Dadurch merkt kein
 * Aufrufer, welches System gerade antwortet; die Umstellung ist für ihn unsichtbar.
 */
public interface Billing {

  /** Umsatzsteuer auf einen Nettobetrag, kaufmännisch auf Cent gerundet. */
  BigDecimal tax(BigDecimal net, String country);

  /** Versandkosten nach Gewicht. */
  BigDecimal shippingCost(int weightInGrams);
}
