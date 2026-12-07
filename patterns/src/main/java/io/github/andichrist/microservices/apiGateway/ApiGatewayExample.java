package io.github.andichrist.microservices.apiGateway;

import java.util.Map;
import java.util.Optional;

import static java.lang.System.out;

/*
 Das Muster "API Gateway" stellt Clients einen einzigen Eingang zu einer Landschaft aus
 vielen Diensten bereit (Chris Richardson, Microservices Patterns, Kapitel 8).

 Ausgangsproblem: Hinter einer App stehen dutzende Microservices. Spricht der Client sie
 direkt an, muss er alle Adressen kennen, jede Anfrage einzeln über das Netz schicken,
 sich bei jedem Dienst authentifizieren und mit den verschiedenen Protokollen der Dienste
 umgehen. Jede Umstrukturierung der Dienste bricht die Clients.

 Lösung: Ein Gateway vor allen Diensten. Es

 1. routet: bildet öffentliche Pfade auf interne Dienste ab (hier über Pfad-Präfixe);
 2. übernimmt Querschnittsaufgaben zentral: Authentifizierung (hier per Bearer-Token),
    Rate Limiting, Logging, TLS, Caching;
 3. setzt zusammen (API Composition): eine Client-Anfrage, mehrere Backend-Aufrufe;
 4. übersetzt Protokolle und Fehler: intern gRPC oder Messaging, extern REST; interne
    Fehler werden zu sauberen Statuscodes (hier 502).

 Variante "Backends for Frontends" (BFF, Sam Newman): je Client-Typ ein eigenes Gateway
 (Web, iOS, Android, Partner-API), zugeschnitten auf dessen Bedürfnisse und meist vom
 jeweiligen Frontend-Team betrieben.

 Der Preis: Das Gateway ist ein weiterer Dienst, der hochverfügbar sein muss, und eine
 zusätzliche Netzwerkstation. Wandert Fachlogik hinein, wird es zum neuen Monolithen —
 dieselbe Gefahr wie beim Message Broker.

 Verwandt: Fassade (GoF) im Großen; Service Discovery (das Gateway findet seine Backends
 typischerweise über eine Registry — server-seitige Discovery); Strangler Fig (das Gateway
 ist der natürliche Ort, um Pfade schrittweise vom Altsystem wegzuleiten).

 In der Praxis: Spring Cloud Gateway, Kong, NGINX, Envoy, AWS API Gateway, Azure APIM.
 */
public class ApiGatewayExample {

  public static void main(String[] args) {
    Service users = request -> Response.ok(
        "{\"name\": \"%s\"}".formatted(request.header(ApiGateway.USER_HEADER).orElse("?")));
    Service orders = request -> Response.ok("[\"B-1\", \"B-2\"]");
    Service catalog = request -> request.path().equals("/42")
        ? Response.ok("{\"id\": 42, \"name\": \"Kaffeemaschine\"}")
        : Response.notFound("Produkt unbekannt");
    Service brokenOrders = _ -> { throw new IllegalStateException("Datenbank weg"); };

    Map<String, String> validTokens = Map.of("token-erika", "erika");
    var gateway = new ApiGateway(token -> Optional.ofNullable(validTokens.get(token)))
        .publicRoute("/api/catalog", catalog)
        .route("/api/users", users)
        .route("/api/orders", orders)
        .route("/api/orders/legacy", brokenOrders)
        .route("/api/dashboard", new DashboardComposer(users, brokenOrders));

    var loggedIn = Map.of("Authorization", "Bearer token-erika");

    show(gateway, "GET /api/catalog/42 (öffentlich)", Request.get("/api/catalog/42", Map.of()));
    show(gateway, "GET /api/users/me ohne Token", Request.get("/api/users/me", Map.of()));
    show(gateway, "GET /api/users/me mit Token", Request.get("/api/users/me", loggedIn));
    show(gateway, "GET /api/users/me mit gefälschtem X-User", Request.get("/api/users/me",
        Map.of("Authorization", "Bearer token-erika", "x-user", "admin")));
    show(gateway, "GET /api/orders/legacy (Backend kaputt)", Request.get("/api/orders/legacy", loggedIn));
    show(gateway, "GET /api/dashboard (Bestellungen fehlen)", Request.get("/api/dashboard", loggedIn));
    show(gateway, "GET /api/unbekannt", Request.get("/api/unbekannt", loggedIn));
  }

  private static void show(ApiGateway gateway, String label, Request request) {
    Response response = gateway.handle(request);
    out.printf("%-45s -> %d %s%n", label, response.status(), response.body());
  }
}
