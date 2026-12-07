package io.github.andichrist.microservices.apiGateway;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * Der einzige Eingang für Clients.
 *
 * <p>Pro Anfrage:
 *
 * <ol>
 *   <li>Route über den längsten passenden Pfad-Präfix finden — sonst 404.
 *   <li>Bei geschützten Routen das Bearer-Token prüfen — sonst 401. Der ermittelte Benutzer
 *       geht als Header {@value #USER_HEADER} an das Backend. Ein vom Client mitgeschickter
 *       {@value #USER_HEADER} wird vorher entfernt, damit sich niemand als jemand anderes
 *       ausgeben kann.
 *   <li>Präfix abschneiden und weiterleiten. Wirft das Backend, wird daraus 502 Bad Gateway
 *       — interne Fehlerdetails gehen nicht an den Client.
 * </ol>
 */
public class ApiGateway {

  public static final String USER_HEADER = "X-User";
  private static final String AUTHORIZATION = "Authorization";
  private static final String BEARER = "Bearer ";

  private record Route(Service service, boolean requiresAuthentication) { }

  private final Map<String, Route> routes = new LinkedHashMap<>();
  private final Function<String, Optional<String>> tokenValidator;

  /**
   * @param tokenValidator liefert zu einem gültigen Token den Benutzernamen, sonst leer
   */
  public ApiGateway(Function<String, Optional<String>> tokenValidator) {
    this.tokenValidator = tokenValidator;
  }

  /** Eine Route, die nur mit gültigem Token erreichbar ist. */
  public ApiGateway route(String prefix, Service service) {
    routes.put(prefix, new Route(service, true));
    return this;
  }

  /** Eine Route ohne Anmeldung, z. B. für einen Produktkatalog. */
  public ApiGateway publicRoute(String prefix, Service service) {
    routes.put(prefix, new Route(service, false));
    return this;
  }

  public Response handle(Request request) {
    Optional<String> prefix = findPrefix(request.path());
    if (prefix.isEmpty()) {
      return Response.notFound("Keine Route für " + request.path());
    }
    Route route = routes.get(prefix.get());

    Map<String, String> addedHeaders = Map.of();
    if (route.requiresAuthentication()) {
      Optional<String> user = authenticate(request);
      if (user.isEmpty()) {
        return new Response(401, "Anmeldung erforderlich");
      }
      addedHeaders = Map.of(USER_HEADER, user.get());
    }

    String remainder = request.path().substring(prefix.get().length());
    Request forwarded = request.forward(remainder.isEmpty() ? "/" : remainder, addedHeaders,
        USER_HEADER, AUTHORIZATION);

    try {
      return route.service().handle(forwarded);
    } catch (RuntimeException e) {
      return new Response(502, "Dienst hinter " + prefix.get() + " nicht verfügbar");
    }
  }

  private Optional<String> findPrefix(String path) {
    return routes.keySet().stream()
        .filter(prefix -> path.equals(prefix) || path.startsWith(prefix + "/"))
        .max(Comparator.comparingInt(String::length));
  }

  private Optional<String> authenticate(Request request) {
    return request.header(AUTHORIZATION)
        .filter(value -> value.startsWith(BEARER))
        .map(value -> value.substring(BEARER.length()))
        .flatMap(tokenValidator);
  }
}
