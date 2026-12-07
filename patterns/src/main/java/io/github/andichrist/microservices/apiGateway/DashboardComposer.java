package io.github.andichrist.microservices.apiGateway;

import java.util.Map;

/**
 * API Composition im Gateway: eine Client-Anfrage, mehrere Backend-Aufrufe, eine Antwort.
 *
 * <p>Ohne Gateway müsste die App für ihre Startseite zwei Anfragen über das (womöglich
 * langsame) Mobilfunknetz schicken und die Ergebnisse selbst zusammensetzen. Fällt der
 * Bestelldienst aus, liefert das Dashboard trotzdem die Benutzerdaten — mit einem Hinweis
 * statt der Bestellungen (graceful degradation).
 */
public class DashboardComposer implements Service {

  private final Service users;
  private final Service orders;

  public DashboardComposer(Service users, Service orders) {
    this.users = users;
    this.orders = orders;
  }

  @Override
  public Response handle(Request request) {
    Map<String, String> headers = request.headers();

    Response user = users.handle(Request.get("/me", headers));
    if (!user.isOk()) {
      return user;
    }

    String orderPart;
    try {
      Response orderList = orders.handle(Request.get("/mine", headers));
      orderPart = orderList.isOk() ? orderList.body() : "\"nicht verfügbar\"";
    } catch (RuntimeException e) {
      orderPart = "\"nicht verfügbar\"";
    }

    return Response.ok("{\"user\": %s, \"orders\": %s}".formatted(user.body(), orderPart));
  }
}
