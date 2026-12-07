package io.github.andichrist.microservices.stranglerFig;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Das Altsystem. Funktioniert seit Jahren, keiner traut sich ran.
 *
 * <p>Es hat einen Fehler, den niemand bemerkt hat: Die Steuer wird abgeschnitten statt
 * kaufmännisch gerundet. Der Schattenbetrieb der Fassade bringt ihn ans Licht.
 */
public class LegacyBilling implements Billing {

  @Override
  public BigDecimal tax(BigDecimal net, String country) {
    BigDecimal rate = switch (country) {
      case "DE" -> new BigDecimal("0.19");
      case "AT" -> new BigDecimal("0.20");
      default -> throw new IllegalArgumentException("Land nicht unterstützt: " + country);
    };
    return net.multiply(rate).setScale(2, RoundingMode.DOWN);
  }

  @Override
  public BigDecimal shippingCost(int weightInGrams) {
    return weightInGrams <= 1000 ? new BigDecimal("4.90") : new BigDecimal("6.90");
  }
}
