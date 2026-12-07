package io.github.andichrist.microservices.apiGateway;

/** Eine stark vereinfachte HTTP-Antwort. */
public record Response(int status, String body) {

  public static Response ok(String body) {
    return new Response(200, body);
  }

  public static Response notFound(String body) {
    return new Response(404, body);
  }

  public boolean isOk() {
    return status == 200;
  }
}
