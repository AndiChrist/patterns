package io.github.andichrist.microservices.apiGateway;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/*
 Prüft die Aufgaben des Gateways: Routing über den längsten Präfix, Authentifizierung und
 Weitergabe des Benutzers, Schutz vor gefälschten Headern, Fehlerübersetzung und API
 Composition. Die Backends sind Spies, die festhalten, welche Anfrage bei ihnen ankam.
 */
class ApiGatewayTest {

  private static final Map<String, String> LOGGED_IN = Map.of("Authorization", "Bearer token-erika");

  private final List<Request> received = new ArrayList<>();
  private final ApiGateway gateway = new ApiGateway(
      token -> token.equals("token-erika") ? Optional.of("erika") : Optional.empty());

  @Test
  void leitet_an_die_route_weiter_und_schneidet_den_praefix_ab() {
    gateway.route("/api/users", spy("users"));

    var response = gateway.handle(Request.get("/api/users/me", LOGGED_IN));

    assertEquals(Response.ok("users"), response);
    assertEquals("/me", received.getFirst().path());
  }

  @Test
  void der_laengste_passende_praefix_gewinnt() {
    gateway.route("/api/orders", spy("orders"));
    gateway.route("/api/orders/archive", spy("archive"));

    assertEquals("archive", gateway.handle(Request.get("/api/orders/archive/2019", LOGGED_IN)).body());
    assertEquals("orders", gateway.handle(Request.get("/api/orders/42", LOGGED_IN)).body());
  }

  @Test
  void praefix_passt_nur_an_segmentgrenzen() {
    gateway.route("/api/users", spy("users"));

    assertEquals(404, gateway.handle(Request.get("/api/usersettings", LOGGED_IN)).status());
    assertEquals("/", forwardedPath("/api/users"));
  }

  @Test
  void unbekannter_pfad_ergibt_404() {
    assertEquals(404, gateway.handle(Request.get("/api/nichts", LOGGED_IN)).status());
  }

  @Test
  void geschuetzte_route_ohne_oder_mit_falschem_token_ergibt_401_und_erreicht_das_backend_nicht() {
    gateway.route("/api/users", spy("users"));

    assertEquals(401, gateway.handle(Request.get("/api/users/me", Map.of())).status());
    assertEquals(401, gateway.handle(Request.get("/api/users/me",
        Map.of("Authorization", "Bearer gefälscht"))).status());
    assertEquals(401, gateway.handle(Request.get("/api/users/me",
        Map.of("Authorization", "token-erika"))).status(), "ohne 'Bearer ' kein gültiges Schema");

    assertTrue(received.isEmpty());
  }

  @Test
  void oeffentliche_route_braucht_kein_token() {
    gateway.publicRoute("/api/catalog", spy("catalog"));

    assertEquals(200, gateway.handle(Request.get("/api/catalog/42", Map.of())).status());
  }

  @Test
  void backend_erhaelt_den_angemeldeten_benutzer_aber_nicht_das_token() {
    gateway.route("/api/users", spy("users"));

    gateway.handle(Request.get("/api/users/me", LOGGED_IN));

    Request forwarded = received.getFirst();
    assertEquals(Optional.of("erika"), forwarded.header(ApiGateway.USER_HEADER));
    assertFalse(forwarded.header("Authorization").isPresent());
  }

  @Test
  void vom_client_gesetzter_benutzer_header_wird_ueberschrieben_egal_in_welcher_schreibweise() {
    gateway.route("/api/users", spy("users"));
    gateway.publicRoute("/api/catalog", spy("catalog"));

    gateway.handle(Request.get("/api/users/me",
        Map.of("Authorization", "Bearer token-erika", "x-USER", "admin")));
    gateway.handle(Request.get("/api/catalog", Map.of("X-User", "admin")));

    assertEquals(Optional.of("erika"), received.get(0).header(ApiGateway.USER_HEADER));
    assertEquals(Optional.empty(), received.get(1).header(ApiGateway.USER_HEADER),
        "auch auf öffentlichen Routen darf kein Client einen Benutzer vorgeben");
  }

  @Test
  void fehler_im_backend_wird_zu_502_ohne_interne_details() {
    gateway.route("/api/orders", _ -> { throw new IllegalStateException("SQL-Fehler in Tabelle ORD_T"); });

    var response = gateway.handle(Request.get("/api/orders", LOGGED_IN));

    assertEquals(502, response.status());
    assertFalse(response.body().contains("SQL"));
  }

  @Test
  void dashboard_setzt_zwei_dienste_zu_einer_antwort_zusammen() {
    Service users = request -> Response.ok("\"" + request.header(ApiGateway.USER_HEADER).orElseThrow() + "\"");
    Service orders = _ -> Response.ok("[\"B-1\"]");
    gateway.route("/api/dashboard", new DashboardComposer(users, orders));

    var response = gateway.handle(Request.get("/api/dashboard", LOGGED_IN));

    assertEquals(Response.ok("{\"user\": \"erika\", \"orders\": [\"B-1\"]}"), response);
  }

  @Test
  void dashboard_liefert_teilergebnis_wenn_ein_dienst_ausfaellt() {
    Service users = _ -> Response.ok("\"erika\"");
    Service orders = _ -> { throw new IllegalStateException("weg"); };
    gateway.route("/api/dashboard", new DashboardComposer(users, orders));

    var response = gateway.handle(Request.get("/api/dashboard", LOGGED_IN));

    assertEquals(Response.ok("{\"user\": \"erika\", \"orders\": \"nicht verfügbar\"}"), response);
  }

  private Service spy(String name) {
    return request -> {
      received.add(request);
      return Response.ok(name);
    };
  }

  private String forwardedPath(String path) {
    gateway.handle(Request.get(path, LOGGED_IN));
    return received.getLast().path();
  }
}
