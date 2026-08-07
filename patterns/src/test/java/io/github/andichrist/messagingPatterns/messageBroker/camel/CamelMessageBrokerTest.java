package io.github.andichrist.messagingPatterns.messageBroker.camel;

import org.apache.camel.CamelContext;
import org.apache.camel.ProducerTemplate;
import org.apache.camel.impl.DefaultCamelContext;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/*
 Derselbe Nachweis wie in MessageBrokerTest, nur gegen die Camel-Route.

 Der Test ist deterministisch, weil "direct:" synchron auf dem aufrufenden Thread
 zustellt: wenn sendBodyAndHeader() zurückkehrt, ist die Nachricht verarbeitet. Deshalb
 kommt der Test ohne Wartezeiten und ohne Polling aus.
 */
class CamelMessageBrokerTest {

  @Test
  void content_based_router_stellt_nach_dem_typ_header_zu() throws Exception {
    List<String> zustellungen = route(template -> {
      template.sendBodyAndHeader("direct:broker", "Bestellung 4711", "type", "order");
      template.sendBodyAndHeader("direct:broker", "Rechnung R-2026-0815", "type", "invoice");
    });

    assertEquals(
        List.of("Auftragsdienst:Bestellung 4711", "Buchhaltung:Rechnung R-2026-0815"),
        zustellungen);
  }

  @Test
  void unbekannter_typ_landet_im_dead_letter_channel() throws Exception {
    List<String> zustellungen =
        route(template ->
            template.sendBodyAndHeader("direct:broker", "Lieferschein L-99", "type", "shipment"));

    assertEquals(List.of("Unzustellbar:Lieferschein L-99"), zustellungen);
  }

  @Test
  void fehlender_typ_header_landet_im_dead_letter_channel() throws Exception {
    List<String> zustellungen =
        route(template -> template.sendBody("direct:broker", "Nachricht ohne Typ"));

    assertEquals(List.of("Unzustellbar:Nachricht ohne Typ"), zustellungen);
  }

  /** Startet die Broker-Route, lässt den Sender laufen und liefert das Zugestellte zurück. */
  private static List<String> route(Sender sender) throws Exception {
    List<String> zustellungen = new ArrayList<>();

    try (CamelContext camelContext = new DefaultCamelContext()) {
      camelContext.addRoutes(
          CamelMessageBrokerSample.routes(
              (endpoint, body) -> zustellungen.add(endpoint + ":" + body)));
      camelContext.start();

      sender.send(camelContext.createProducerTemplate());

      camelContext.stop();
    }

    return zustellungen;
  }

  @FunctionalInterface
  private interface Sender {
    void send(ProducerTemplate template);
  }
}
