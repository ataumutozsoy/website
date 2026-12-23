package com.ataumutozsoy.website.auth.web;

import static com.ataumutozsoy.website.support.PostgresDatabase.admin;
import static org.assertj.core.api.Assertions.assertThat;

import com.ataumutozsoy.website.support.PostgresDatabase;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.context.ConfigurableApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Spec 0007, AC-9 (review round 4, M-1): an admin-API error raised in the filter chain, not a
 * controller, is still Problem Details with no internals and with {@code X-Robots-Tag}. Real
 * Tomcat: MockMvc does no ERROR dispatch, and Tomcat's own error page is what this replaces. Each
 * case has a database of its own, so cutting one off touches no other test.
 */
class FilterChainErrorProblemIT {

  private static final JsonMapper JSON = new JsonMapper();
  private static final HttpClient HTTP = HttpClient.newHttpClient();

  @BeforeAll
  static void database() {
    PostgresDatabase.ensureStarted();
  }

  private static HttpResponse<String> get(String base, String path, String sessionCookie)
      throws Exception {
    HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(base + path));
    if (sessionCookie != null) {
      request.header("Cookie", "SESSION=" + sessionCookie);
    }
    return HTTP.send(request.build(), HttpResponse.BodyHandlers.ofString());
  }

  private static JsonNode problemWithoutInternals(HttpResponse<String> response) throws Exception {
    assertThat(response.headers().firstValue("Content-Type").orElse(""))
        .as("Content-Type; body was: %s", response.body())
        .startsWith("application/problem+json");
    assertThat(response.headers().firstValue("X-Robots-Tag")).hasValue("noindex");
    assertThat(response.body())
        .doesNotContain("Exception")
        .doesNotContain("JDBC")
        .doesNotContain("Hikari")
        .doesNotContain("SQL")
        .doesNotContain("at org.")
        .doesNotContain("<html");
    return JSON.readTree(response.body());
  }

  @Test
  void aSessionLookupWhileTheDatabaseIsDownIsA503Problem() throws Exception {
    String database = SessionStoreIT.freshDatabase();
    // The database is cut off and three session lookups follow; with the pool's restored 30 s
    // timeout each would wait that long before failing. A short pool timeout keeps the test fast
    // and
    // changes no assertion (spec 0014, plan check round 1, M-2).
    try (ConfigurableApplicationContext app =
        SessionStoreIT.start(database, "--spring.datasource.hikari.connection-timeout=500")) {
      String base = SessionStoreIT.base(app);
      String session = SessionStoreIT.signIn(base);

      admin("ALTER DATABASE " + database + " ALLOW_CONNECTIONS false");
      admin(
          "SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE datname = '"
              + database
              + "'");

      for (String path : new String[] {"/api/admin/session", "/api/auth/session"}) {
        HttpResponse<String> signedIn = get(base, path, session);
        assertThat(signedIn.statusCode()).as(path).isEqualTo(503);
        JsonNode problem = problemWithoutInternals(signedIn);
        assertThat(problem.get("correlationId").asString()).matches("[0-9a-f-]{36}");
      }

      HttpResponse<String> forged = get(base, "/api/admin/session", "Zm9vYmFy");
      assertThat(forged.statusCode()).isEqualTo(503);
      problemWithoutInternals(forged);
    } finally {
      admin("ALTER DATABASE " + database + " ALLOW_CONNECTIONS true");
    }
  }

  @Test
  void aFirewallRejectionOnTheAdminApiIsA400Problem() throws Exception {
    String database = SessionStoreIT.freshDatabase();
    try (ConfigurableApplicationContext app = SessionStoreIT.start(database)) {
      String base = SessionStoreIT.base(app);
      for (String path : new String[] {"/api/admin/x;y=1", "/api/auth//session"}) {
        HttpResponse<String> rejected = get(base, path, null);
        assertThat(rejected.statusCode()).as(path).isEqualTo(400);
        JsonNode problem = problemWithoutInternals(rejected);
        assertThat(problem.get("detail").asString()).isEqualTo("The request was refused.");
        assertThat(rejected.body()).doesNotContain(path);
      }
    }
  }
}
