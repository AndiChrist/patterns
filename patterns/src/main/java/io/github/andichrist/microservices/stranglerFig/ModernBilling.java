package io.github.andichrist.microservices.stranglerFig;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

/** Das neue System: tabellengetrieben, mit mehr Ländern und korrekter Rundung. */
public class ModernBilling implements Billing {

  private static final Map<String, BigDecimal> VAT_RATES = Map.of(
      "DE", new BigDecimal("0.19"),
      "AT", new BigDecimal("0.20"),
      "CH", new BigDecimal("0.081"));

  @Override
  public BigDecimal tax(BigDecimal net, String country) {
    BigDecimal rate = VAT_RATES.get(country);
    if (rate == null) {
      throw new IllegalArgumentException("Land nicht unterstützt: " + country);
    }
    return net.multiply(rate).setScale(2, RoundingMode.HALF_UP);
  }

  @Override
  public BigDecimal shippingCost(int weightInGrams) {
    return weightInGrams <= 1000 ? new BigDecimal("4.90") : new BigDecimal("6.90");
  }
}
