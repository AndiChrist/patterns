package io.github.andichrist.microservices.apiGateway;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Eine stark vereinfachte HTTP-Anfrage — genug, um Routing und Header zu zeigen.
 *
 * <p>Header-Namen sind wie in HTTP unabhängig von Groß- und Kleinschreibung; intern werden
 * sie klein gespeichert. Sonst könnte ein Client z. B. {@code x-user} statt {@code X-User}
 * schicken und am Gateway vorbeischmuggeln, was dieses entfernen soll.
 */
public record Request(String method, String path, Map<String, String> headers) {

  public Request {
    headers = headers.entrySet().stream()
        .collect(Collectors.toUnmodifiableMap(e -> normalize(e.getKey()), Map.Entry::getValue));
  }

  public static Request get(String path, Map<String, String> headers) {
    return new Request("GET", path, headers);
  }

  public Optional<String> header(String name) {
    return Optional.ofNullable(headers.get(normalize(name)));
  }

  /** Dieselbe Anfrage mit anderem Pfad, ohne die genannten und mit den zusätzlichen Headern. */
  Request forward(String newPath, Map<String, String> addedHeaders, String... removedHeaders) {
    Map<String, String> newHeaders = new HashMap<>(headers);
    for (String removed : removedHeaders) {
      newHeaders.remove(normalize(removed));
    }
    newHeaders.putAll(addedHeaders);
    return new Request(method, newPath, newHeaders);
  }

  private static String normalize(String headerName) {
    return headerName.toLowerCase(Locale.ROOT);
  }
}
