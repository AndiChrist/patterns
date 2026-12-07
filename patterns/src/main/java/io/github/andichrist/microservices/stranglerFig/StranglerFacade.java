package io.github.andichrist.microservices.stranglerFig;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * Die Fassade, hinter der das Altsystem Stück für Stück abgelöst wird.
 *
 * <p>Je Operation gibt es einen Routing-Modus, der sich zur Laufzeit umstellen lässt:
 *
 * <ul>
 *   <li>{@link Mode#LEGACY}: nur das Altsystem — der Ausgangszustand.
 *   <li>{@link Mode#SHADOW}: das Altsystem antwortet, das neue rechnet im Hintergrund mit;
 *       Abweichungen und Fehler des neuen Systems werden aufgezeichnet, erreichen den
 *       Aufrufer aber nie (Parallelbetrieb, "dark launch").
 *   <li>{@link Mode#MODERN}: nur das neue System. Steht jede Operation hierauf, wird das
 *       Altsystem nicht mehr aufgerufen und kann abgeschaltet werden.
 * </ul>
 *
 * <p>Der Rückweg ist jederzeit offen: Zeigt das neue System in Produktion Probleme, stellt
 * man die Operation einfach zurück auf LEGACY.
 */
public class StranglerFacade implements Billing {

  public enum Operation { TAX, SHIPPING }

  public enum Mode { LEGACY, SHADOW, MODERN }

  /** Eine im Schattenbetrieb beobachtete Abweichung. */
  public record Mismatch(Operation operation, String arguments, Object legacyResult, Object modernResult) { }

  private final Billing legacy;
  private final Billing modern;
  private final Map<Operation, Mode> routes = new EnumMap<>(Operation.class);
  private final List<Mismatch> mismatches = new ArrayList<>();

  public StranglerFacade(Billing legacy, Billing modern) {
    this.legacy = legacy;
    this.modern = modern;
    for (Operation operation : Operation.values()) {
      routes.put(operation, Mode.LEGACY);
    }
  }

  public void route(Operation operation, Mode mode) {
    routes.put(operation, mode);
  }

  public Mode mode(Operation operation) {
    return routes.get(operation);
  }

  public List<Mismatch> mismatches() {
    return List.copyOf(mismatches);
  }

  @Override
  public BigDecimal tax(BigDecimal net, String country) {
    return dispatch(Operation.TAX, net + ", " + country, billing -> billing.tax(net, country));
  }

  @Override
  public BigDecimal shippingCost(int weightInGrams) {
    return dispatch(Operation.SHIPPING, weightInGrams + " g", billing -> billing.shippingCost(weightInGrams));
  }

  private <T> T dispatch(Operation operation, String arguments, Function<Billing, T> call) {
    return switch (routes.get(operation)) {
      case LEGACY -> call.apply(legacy);
      case MODERN -> call.apply(modern);
      case SHADOW -> {
        T legacyResult = call.apply(legacy);
        compareWithModern(operation, arguments, call, legacyResult);
        yield legacyResult;
      }
    };
  }

  private <T> void compareWithModern(Operation operation, String arguments, Function<Billing, T> call,
                                     T legacyResult) {
    Object modernResult;
    try {
      modernResult = call.apply(modern);
    } catch (RuntimeException e) {
      modernResult = e;
    }
    if (!Objects.equals(legacyResult, modernResult)) {
      mismatches.add(new Mismatch(operation, arguments, legacyResult, modernResult));
    }
  }
}
