package io.github.andichrist.microservices.stranglerFig;

import io.github.andichrist.microservices.stranglerFig.StranglerFacade.Mismatch;
import io.github.andichrist.microservices.stranglerFig.StranglerFacade.Mode;
import io.github.andichrist.microservices.stranglerFig.StranglerFacade.Operation;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/*
 Prüft die Zusagen der Strangler-Fassade: Sie leitet je Operation an das richtige System,
 der Schattenbetrieb ändert für den Aufrufer nichts und deckt Abweichungen auf, und am Ende
 wird das Altsystem gar nicht mehr gerufen.

 Beide Systeme sind in Spies eingewickelt (siehe testing/testDoubles), die mitschreiben,
 wer gerufen wurde.
 */
class StranglerFacadeTest {

  private final List<String> calls = new ArrayList<>();
  private final StranglerFacade facade = new StranglerFacade(
      new RecordingBilling("alt", new LegacyBilling(), calls),
      new RecordingBilling("neu", new ModernBilling(), calls));

  @Test
  void anfangs_geht_alles_an_das_altsystem() {
    facade.tax(new BigDecimal("10.00"), "DE");
    facade.shippingCost(500);

    assertEquals(List.of("alt:tax", "alt:shipping"), calls);
  }

  @Test
  void umgestellte_operation_geht_an_das_neue_system_die_anderen_bleiben_beim_alten() {
    facade.route(Operation.TAX, Mode.MODERN);

    facade.tax(new BigDecimal("10.00"), "DE");
    facade.shippingCost(500);

    assertEquals(List.of("neu:tax", "alt:shipping"), calls);
  }

  @Test
  void schattenbetrieb_liefert_das_ergebnis_des_altsystems_und_ruft_beide() {
    facade.route(Operation.TAX, Mode.SHADOW);

    // 12.34 * 0.19 = 2.3446 -> alt abgeschnitten 2.34, neu gerundet 2.34: gleich
    assertEquals(new BigDecimal("2.34"), facade.tax(new BigDecimal("12.34"), "DE"));

    assertEquals(List.of("alt:tax", "neu:tax"), calls);
    assertTrue(facade.mismatches().isEmpty());
  }

  @Test
  void schattenbetrieb_zeichnet_abweichungen_auf() {
    facade.route(Operation.TAX, Mode.SHADOW);

    // 99.99 * 0.19 = 18.9981 -> alt 18.99, neu 19.00
    var result = facade.tax(new BigDecimal("99.99"), "DE");

    assertEquals(new BigDecimal("18.99"), result, "der Aufrufer bekommt weiterhin das alte Ergebnis");
    assertEquals(List.of(new Mismatch(Operation.TAX, "99.99, DE", new BigDecimal("18.99"), new BigDecimal("19.00"))),
        facade.mismatches());
  }

  @Test
  void fehler_des_neuen_systems_im_schattenbetrieb_erreichen_den_aufrufer_nicht() {
    var brokenModern = new Billing() {
      @Override public BigDecimal tax(BigDecimal net, String country) { throw new IllegalStateException("neu kaputt"); }
      @Override public BigDecimal shippingCost(int weightInGrams) { throw new IllegalStateException("neu kaputt"); }
    };
    var shadowed = new StranglerFacade(new LegacyBilling(), brokenModern);
    shadowed.route(Operation.SHIPPING, Mode.SHADOW);

    assertEquals(new BigDecimal("4.90"), shadowed.shippingCost(500));

    var mismatch = shadowed.mismatches().getFirst();
    assertInstanceOf(IllegalStateException.class, mismatch.modernResult());
  }

  @Test
  void sind_alle_operationen_umgestellt_wird_das_altsystem_nicht_mehr_gerufen() {
    for (Operation operation : Operation.values()) {
      facade.route(operation, Mode.MODERN);
    }

    facade.tax(new BigDecimal("10.00"), "CH");
    facade.shippingCost(1500);

    assertTrue(calls.stream().noneMatch(call -> call.startsWith("alt:")));
  }

  @Test
  void umstellung_ist_jederzeit_umkehrbar() {
    facade.route(Operation.TAX, Mode.MODERN);
    facade.route(Operation.TAX, Mode.LEGACY);

    facade.tax(new BigDecimal("10.00"), "DE");

    assertEquals(List.of("alt:tax"), calls);
  }

  /** Spy: reicht an das echte System durch und schreibt mit, wer gerufen wurde. */
  private record RecordingBilling(String name, Billing delegate, List<String> calls) implements Billing {

    @Override
    public BigDecimal tax(BigDecimal net, String country) {
      calls.add(name + ":tax");
      return delegate.tax(net, country);
    }

    @Override
    public BigDecimal shippingCost(int weightInGrams) {
      calls.add(name + ":shipping");
      return delegate.shippingCost(weightInGrams);
    }
  }
}
