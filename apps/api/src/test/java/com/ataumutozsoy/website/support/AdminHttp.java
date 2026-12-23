package com.ataumutozsoy.website.support;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;

/**
 * The admin sign-in over real HTTP, for integration tests in any package (spec 0015, plan check
 * round 1, L-2). The CSRF token is always fetched without a session cookie (round 2, L-1).
 */
public final class AdminHttp {

  /** The header the web sets from its socket peer (spec 0007, R-3). */
  public static final String CLIENT_ADDRESS_HEADER = "X-Client-Address";

  private static final JsonMapper JSON = new JsonMapper();
  private static final HttpClient HTTP = HttpClient.newHttpClient();

  private AdminHttp() {}

  /** A CSRF token and the value of the cookie that carries it. */
  public record Csrf(String token, String cookie) {}

  public static Csrf csrf(String base) throws Exception {
    HttpResponse<String> response =
        HTTP.send(
            HttpRequest.newBuilder(URI.create(base + "/api/auth/csrf")).build(),
            HttpResponse.BodyHandlers.ofString());
    String token = JSON.readTree(response.body()).get("token").asString();
    return new Csrf(token, cookieValue(response, "XSRF-TOKEN"));
  }

  public static HttpResponse<String> signInResponse(String base, String username, String password)
      throws Exception {
    return signInResponse(base, username, password, null);
  }

  /** A sign-in that also sends {@code SESSION=<session>} when {@code session} is not null. */
  public static HttpResponse<String> signInResponse(
      String base, String username, String password, String session) throws Exception {
    Csrf csrf = csrf(base);
    String cookies =
        "XSRF-TOKEN=" + csrf.cookie() + (session == null ? "" : "; SESSION=" + session);
    String body = JSON.writeValueAsString(Map.of("username", username, "password", password));
    return HTTP.send(
        HttpRequest.newBuilder(URI.create(base + "/api/auth/session"))
            .header("content-type", "application/json")
            .header("cookie", cookies)
            .header("X-XSRF-TOKEN", csrf.token())
            .header(CLIENT_ADDRESS_HEADER, "192.0.2.77")
            .POST(HttpRequest.BodyPublishers.ofString(body))
            .build(),
        HttpResponse.BodyHandlers.ofString());
  }

  public static String cookieValue(HttpResponse<?> response, String name) {
    return response.headers().allValues("set-cookie").stream()
        .filter(v -> v.startsWith(name + "="))
        .map(v -> v.substring(name.length() + 1, v.indexOf(';')))
        .findFirst()
        .orElseThrow();
  }
}
