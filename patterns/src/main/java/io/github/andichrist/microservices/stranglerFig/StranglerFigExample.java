package io.github.andichrist.microservices.stranglerFig;

import io.github.andichrist.microservices.stranglerFig.StranglerFacade.Mode;
import io.github.andichrist.microservices.stranglerFig.StranglerFacade.Operation;

import java.math.BigDecimal;

import static java.lang.System.out;

/*
 Das Muster "Strangler Fig" (Würgefeige) hat Martin Fowler 2004 benannt, nach einer
 Feigenart in australischen Regenwäldern: Sie keimt in der Krone eines Baumes, wächst mit
 ihren Wurzeln an ihm herab und umschließt ihn, bis der ursprüngliche Baum abstirbt und
 nur die Feige stehen bleibt.

 Ausgangsproblem: Ein Altsystem soll abgelöst werden. Der "Big Bang" — alles neu schreiben
 und an einem Stichtag umschalten — scheitert notorisch: Er dauert Jahre, in denen das
 Altsystem weiterentwickelt werden muss, liefert erst am Ende Nutzen, und am Stichtag
 tauchen all die undokumentierten Eigenheiten auf, auf die sich jemand verlassen hat.

 Lösung: Das neue System wächst um das alte herum.

 1. Abfangen: Eine Fassade (Proxy, API-Gateway, Routing-Schicht) schiebt sich vor das
    Altsystem. Zunächst reicht sie alles nur durch.
 2. Ablösen: Funktion für Funktion wird im neuen System gebaut und die Fassade so
    umgestellt, dass sie diese Funktion dorthin leitet. Jeder Schritt ist klein, einzeln
    auslieferbar und jederzeit umkehrbar.
 3. Abschalten: Läuft keine Funktion mehr über das Altsystem, wird es entfernt.

 Bewährte Ergänzungen, beide hier gezeigt:

 - Schattenbetrieb (parallel run): Das neue System rechnet mit, ohne dass sein Ergebnis
   verwendet wird. Abweichungen zeigen, wo es sich anders verhält — mal ist das neue
   System falsch, mal (wie hier) das alte. GitHub nennt das Werkzeug dafür "Scientist".
 - Umschalten zur Laufzeit statt per Deployment, z. B. über Feature Flags.

 Verwandt: Branch by Abstraction (dasselbe innerhalb einer Codebasis), Anti-Corruption
 Layer (übersetzt zwischen altem und neuem Modell), Fassade und Proxy (GoF).

 Vorsicht: Teilt sich das neue System die Datenbank mit dem alten, ist die Ablösung nur
 halb erledigt. Die Daten müssen genauso schrittweise umziehen wie die Funktionen.
 */
public class StranglerFigExample {

  public static void main(String[] args) {
    var billing = new StranglerFacade(new LegacyBilling(), new ModernBilling());
    BigDecimal[] netAmounts = {new BigDecimal("10.00"), new BigDecimal("12.34"), new BigDecimal("99.99")};

    out.println("Phase 1 — Schattenbetrieb für die Steuer:");
    billing.route(Operation.TAX, Mode.SHADOW);
    for (BigDecimal net : netAmounts) {
      out.printf("  Steuer auf %s EUR: %s EUR%n", net, billing.tax(net, "DE"));
    }
    billing.mismatches().forEach(m -> out.printf("  Abweichung bei (%s): alt %s, neu %s%n",
        m.arguments(), m.legacyResult(), m.modernResult()));

    out.println("Phase 2 — Abweichung geklärt (das Altsystem rundete falsch), Steuer auf neu:");
    billing.route(Operation.TAX, Mode.MODERN);
    out.printf("  Steuer auf 12.34 EUR: %s EUR, jetzt auch für CH: %s EUR%n",
        billing.tax(new BigDecimal("12.34"), "DE"), billing.tax(new BigDecimal("12.34"), "CH"));

    out.println("Phase 3 — Versand ebenfalls umgestellt, das Altsystem kann weg:");
    billing.route(Operation.SHIPPING, Mode.MODERN);
    out.printf("  Versand 1500 g: %s EUR%n", billing.shippingCost(1500));
  }
}
