package com.ataumutozsoy.website.auth.web;

import static com.ataumutozsoy.website.support.PostgresDatabase.ADMIN_SENTINEL_PASSWORD;
import static com.ataumutozsoy.website.support.PostgresDatabase.ADMIN_USERNAME;
import static com.ataumutozsoy.website.support.PostgresDatabase.admin;
import static org.assertj.core.api.Assertions.assertThat;

import com.ataumutozsoy.website.WebsiteApplication;
import com.ataumutozsoy.website.support.PostgresDatabase;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.session.Session;
import org.springframework.session.SessionRepository;
import org.springframework.session.jdbc.JdbcIndexedSessionRepository;
import tools.jackson.databind.json.JsonMapper;

/**
 * Spec 0007, AC-7 (R-4) on the real session store, over HTTP. Each case has a database of its own
 * (plan check round 1, L-5).
 *
 * <p>Spring Session decides expiry with its own clock from {@code last_access_time}, so the idle
 * limit is reached by moving that column back; the cleanup is run directly; the 8-hour limit by
 * moving the stored sign-in time back (plan check round 2, L-1; round 1, L-3).
 */
class SessionStoreIT {

  private static final JsonMapper JSON = new JsonMapper();
  private static final HttpClient HTTP = HttpClient.newHttpClient();

  @BeforeAll
  static void database() {
    PostgresDatabase.ensureStarted();
  }

  static String freshDatabase() {
    String name = "sessions_" + UUID.randomUUID().toString().replace("-", "");
    admin("CREATE DATABASE " + name);
    return name;
  }

  static ConfigurableApplicationContext start(String database, String... extraArgs) {
    String[] args = {"--DB_NAME=" + database, "--server.port=0", "--management.server.port=0"};
    String[] all = java.util.Arrays.copyOf(args, args.length + extraArgs.length);
    System.arraycopy(extraArgs, 0, all, args.length, extraArgs.length);
    return new SpringApplication(WebsiteApplication.class).run(all);
  }

  static String base(ConfigurableApplicationContext app) {
    int port = ((WebServerApplicationContext) app).getWebServer().getPort();
    return "http://localhost:" + port;
  }

  static String cookieValue(HttpResponse<?> response, String name) {
    return response.headers().allValues("set-cookie").stream()
        .filter(v -> v.startsWith(name + "="))
        .map(v -> v.substring(name.length() + 1, v.indexOf(';')))
        .findFirst()
        .orElseThrow();
  }

  /** Signs in over HTTP and returns the SESSION cookie's value. */
  static String signIn(String base) throws Exception {
    HttpResponse<String> response = signInResponse(base);
    assertThat(response.statusCode()).isEqualTo(200);
    return cookieValue(response, "SESSION");
  }

  static HttpResponse<String> signInResponse(String base) throws Exception {
    HttpResponse<String> csrf =
        HTTP.send(
            HttpRequest.newBuilder(URI.create(base + "/api/auth/csrf")).build(),
            HttpResponse.BodyHandlers.ofString());
    String token = JSON.readTree(csrf.body()).get("token").asString();
    String body =
        JSON.writeValueAsString(
            Map.of("username", ADMIN_USERNAME, "password", ADMIN_SENTINEL_PASSWORD));
    HttpResponse<String> response =
        HTTP.send(
            HttpRequest.newBuilder(URI.create(base + "/api/auth/session"))
                .header("content-type", "application/json")
                .header("cookie", "XSRF-TOKEN=" + cookieValue(csrf, "XSRF-TOKEN"))
                .header("X-XSRF-TOKEN", token)
                .header(ClientAddress.HEADER, "192.0.2.77")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build(),
            HttpResponse.BodyHandlers.ofString());
    return response;
  }

  static int whoAmI(String base, String session) throws Exception {
    return HTTP.send(
            HttpRequest.newBuilder(URI.create(base + "/api/auth/session"))
                .header("cookie", "SESSION=" + session)
                .build(),
            HttpResponse.BodyHandlers.discarding())
        .statusCode();
  }

  /** The cookie carries the session id Base64-encoded (Spring Session's default). */
  static String sessionId(String cookie) {
    return new String(Base64.getDecoder().decode(cookie), StandardCharsets.UTF_8);
  }

  static int rows(ConfigurableApplicationContext app) {
    return app.getBean(JdbcTemplate.class)
        .queryForObject("SELECT count(*) FROM spring_session", Integer.class);
  }

  @Test
  void theSessionAndCsrfCookiesAreStrictOnTheRealServer() throws Exception {
    // Over Tomcat, not MockMvc: a mock servlet context does not write cookie attributes the way
    // the real server does.
    try (ConfigurableApplicationContext app = start(freshDatabase())) {
      HttpResponse<String> csrf =
          HTTP.send(
              HttpRequest.newBuilder(URI.create(base(app) + "/api/auth/csrf")).build(),
              HttpResponse.BodyHandlers.ofString());
      assertThat(setCookieLine(csrf, "XSRF-TOKEN")).satisfies(SessionStoreIT::strict);
      assertThat(csrf.headers().allValues("set-cookie")).noneMatch(v -> v.startsWith("SESSION="));

      HttpResponse<String> signedIn = signInResponse(base(app));
      assertThat(signedIn.statusCode()).isEqualTo(200);
      assertThat(setCookieLine(signedIn, "SESSION")).satisfies(SessionStoreIT::strict);
    }
  }

  static String setCookieLine(HttpResponse<?> response, String name) {
    return response.headers().allValues("set-cookie").stream()
        .filter(v -> v.startsWith(name + "="))
        .findFirst()
        .orElseThrow();
  }

  static void strict(String setCookie) {
    assertThat(setCookie)
        .contains("HttpOnly")
        .contains("Secure")
        .containsIgnoringCase("SameSite=Strict");
  }

  @Test
  void aSessionEndsAfterThirtyMinutesIdle() throws Exception {
    try (ConfigurableApplicationContext app = start(freshDatabase())) {
      String session = signIn(base(app));
      assertThat(whoAmI(base(app), session)).isEqualTo(200);

      app.getBean(JdbcTemplate.class)
          .update(
              "UPDATE spring_session SET last_access_time = last_access_time - ?"
                  + " WHERE session_id = ?",
              Duration.ofMinutes(31).toMillis(),
              sessionId(session));

      assertThat(whoAmI(base(app), session)).isEqualTo(401);
    }
  }

  @Test
  void aSessionJustUnderThirtyMinutesIdleStays() throws Exception {
    try (ConfigurableApplicationContext app = start(freshDatabase())) {
      String session = signIn(base(app));
      app.getBean(JdbcTemplate.class)
          .update(
              "UPDATE spring_session SET last_access_time = last_access_time - ?"
                  + " WHERE session_id = ?",
              Duration.ofMinutes(29).toMillis(),
              sessionId(session));

      assertThat(whoAmI(base(app), session)).isEqualTo(200);
    }
  }

  @Test
  void aBusySessionEndsEightHoursAfterSignIn() throws Exception {
    try (ConfigurableApplicationContext app = start(freshDatabase())) {
      String session = signIn(base(app));
      // Through the interface: the JDBC session class itself is not public.
      @SuppressWarnings("unchecked")
      SessionRepository<Session> sessions =
          (SessionRepository<Session>) (SessionRepository<?>) app.getBean(SessionRepository.class);
      Session stored = sessions.findById(sessionId(session));
      stored.setAttribute(
          AbsoluteSessionTimeoutFilter.SIGNED_IN_AT,
          Instant.now().minus(Duration.ofHours(8)).toEpochMilli());
      sessions.save(stored);

      // The first request after the limit is already refused (plan check round 2, L-3).
      assertThat(whoAmI(base(app), session)).isEqualTo(401);
      assertThat(rows(app)).isZero();
    }
  }

  @Test
  void aValidSessionSurvivesARestart() throws Exception {
    String database = freshDatabase();
    String session;
    try (ConfigurableApplicationContext app = start(database)) {
      session = signIn(base(app));
    }
    try (ConfigurableApplicationContext app = start(database)) {
      assertThat(whoAmI(base(app), session)).isEqualTo(200);
    }
  }

  @Test
  void expiredSessionsAreDeletedByTheCleanup() throws Exception {
    try (ConfigurableApplicationContext app = start(freshDatabase())) {
      String expired = signIn(base(app));
      String current = signIn(base(app));
      app.getBean(JdbcTemplate.class)
          .update(
              "UPDATE spring_session SET last_access_time = 0, expiry_time = 0"
                  + " WHERE session_id = ?",
              sessionId(expired));

      app.getBean(JdbcIndexedSessionRepository.class).cleanUpExpiredSessions();

      assertThat(rows(app)).isEqualTo(1);
      assertThat(whoAmI(base(app), current)).isEqualTo(200);
    }
  }
}
