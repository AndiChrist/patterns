package io.github.andichrist.messagingPatterns.messageBroker.camel;

import org.apache.camel.CamelContext;
import org.apache.camel.builder.RouteBuilder;
import org.apache.camel.impl.DefaultCamelContext;

import java.util.function.BiConsumer;

import static java.lang.System.out;

/*
 Dasselbe Muster wie im Elternpaket, aber so umgesetzt, wie man es in der Praxis baut:
 mit Apache Camel.

 "direct:broker" ist der eine Eingangskanal, den alle Sender kennen. Die choice()-Klausel
 ist die Routing-Tabelle des Brokers — ein Content-Based Router, der anhand des Headers
 "type" entscheidet. Die otherwise()-Klausel ist der Dead Letter Channel.

 Der Gewinn gegenüber der handgeschriebenen Variante: Die angeschlossenen Systeme müssen
 nicht im selben Prozess laufen. Aus "direct:orderService" wird in einer echten Landschaft
 ein "jms:queue:orders", "kafka:orders" oder "http://..." — die Routing-Logik bleibt
 unverändert.

 Die Empfänger schreiben nicht selbst nach System.out, sondern in eine übergebene Senke
 (endpoint, body). Dadurch bleibt die Routing-Entscheidung prüfbar, ohne dass der Test die
 Konsole abfangen müsste.
 */
public class CamelMessageBrokerSample {

  public static void main(String[] args) throws Exception {
    try (CamelContext camelContext = new DefaultCamelContext()) {
      camelContext.getCamelContextExtension().setName("Message Broker Sample");
      camelContext.addRoutes(routes());
      camelContext.start();

      // Der Sender kennt nur den Eingangskanal des Brokers, keinen Empfänger.
      var template = camelContext.createProducerTemplate();
      template.sendBodyAndHeader("direct:broker", "Bestellung 4711", "type", "order");
      template.sendBodyAndHeader("direct:broker", "Rechnung R-2026-0815", "type", "invoice");
      template.sendBodyAndHeader("direct:broker", "Lieferschein L-99", "type", "shipment");

      camelContext.stop();
    }
  }

  static RouteBuilder routes() {
    return routes(CamelMessageBrokerSample::print);
  }

  static RouteBuilder routes(BiConsumer<String, String> sink) {
    return new RouteBuilder() {

      @Override
      public void configure() {

        // Der Broker: ein Eingang, zentrale Routing-Entscheidung, viele Ausgänge.
        from("direct:broker")
            .choice()
              .when(header("type").isEqualTo("order")).to("direct:orderService")
              .when(header("type").isEqualTo("invoice")).to("direct:invoiceService")
              .otherwise().to("direct:deadLetter")
            .end()
            .setId("Broker");

        // Die angeschlossenen Systeme (EIP Message Endpoints).
        from("direct:orderService")
            .process(e -> sink.accept("Auftragsdienst", e.getMessage().getBody(String.class)))
            .setId("OrderService");

        from("direct:invoiceService")
            .process(e -> sink.accept("Buchhaltung", e.getMessage().getBody(String.class)))
            .setId("InvoiceService");

        from("direct:deadLetter")
            .process(e -> sink.accept("Unzustellbar", e.getMessage().getBody(String.class)))
            .setId("DeadLetterChannel");
      }
    };
  }

  static void print(final String endpoint, final String body) {
    out.printf("%-15s %s%n", endpoint + ":", body);
  }
}
