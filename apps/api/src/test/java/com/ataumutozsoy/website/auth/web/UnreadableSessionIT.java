package com.ataumutozsoy.website.auth.web;

import static com.ataumutozsoy.website.support.PostgresDatabase.ADMIN_SENTINEL_PASSWORD;
import static com.ataumutozsoy.website.support.PostgresDatabase.ADMIN_USERNAME;
import static com.ataumutozsoy.website.support.PostgresDatabase.SENTINEL_PASSWORD;
import static org.assertj.core.api.Assertions.assertThat;

import com.ataumutozsoy.website.support.AdminHttp;
import com.ataumutozsoy.website.support.PostgresDatabase;
import java.io.ByteArrayOutputStream;
import java.io.ObjectOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Spec 0015, CB-1: a stored session whose sign-in data can no longer be read counts as no session,
 * on every route, over the real server and session store (plan check round 1, M-1).
 */
@ExtendWith(OutputCaptureExtension.class)
class UnreadableSessionIT {

  private static final HttpClient HTTP = HttpClient.newHttpClient();
  private static final String WRONG_PASSWORD = "wrong-password-7c19d4ae";
  private static final String REMOVED = "Unreadable stored session removed";

  @BeforeAll
  static void database() {
    PostgresDatabase.ensureStarted();
  }

  /** A valid Java serialization stream naming a class that does not exist (an older version). */
  static byte[] unknownClass() throws Exception {
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
      out.writeObject(new ArrayList<>(List.of("x")));
    }
    byte[] stream = bytes.toByteArray();
    byte[] name = "java.util.ArrayList".getBytes(StandardCharsets.UTF_8);
    byte[] other = "java.util.ArrayLisX".getBytes(StandardCharsets.UTF_8);
    int at = indexOf(stream, name);
    assertThat(at).isPositive();
    System.arraycopy(other, 0, stream, at, other.length);
    return stream;
  }

  static int indexOf(byte[] haystack, byte[] needle) {
    for (int i = 0; i <= haystack.length - needle.length; i++) {
      if (Arrays.equals(haystack, i, i + needle.length, needle, 0, needle.length)) {
        return i;
      }
    }
    return -1;
  }

  static byte[] storedContext(ConfigurableApplicationContext app, String session) {
    return app.getBean(JdbcTemplate.class)
        .queryForObject(
            "SELECT a.attribute_bytes FROM spring_session_attributes a"
                + " JOIN spring_session s ON s.primary_id = a.session_primary_id"
                + " WHERE s.session_id = ? AND a.attribute_name = 'SPRING_SECURITY_CONTEXT'",
            byte[].class,
            SessionStoreIT.sessionId(session));
  }

  static void replaceContext(ConfigurableApplicationContext app, String session, byte[] bytes) {
    int updated =
        app.getBean(JdbcTemplate.class)
            .update(
                "UPDATE spring_session_attributes SET attribute_bytes = ?"
                    + " WHERE attribute_name = 'SPRING_SECURITY_CONTEXT' AND session_primary_id ="
                    + " (SELECT primary_id FROM spring_session WHERE session_id = ?)",
                bytes,
                SessionStoreIT.sessionId(session));
    assertThat(updated).isEqualTo(1);
  }

  static int rowsFor(ConfigurableApplicationContext app, String session) {
    return app.getBean(JdbcTemplate.class)
        .queryForObject(
            "SELECT count(*) FROM spring_session WHERE session_id = ?",
            Integer.class,
            SessionStoreIT.sessionId(session));
  }

  static HttpResponse<String> get(String base, String path, String session) throws Exception {
    return HTTP.send(
        HttpRequest.newBuilder(URI.create(base + path))
            .header("cookie", "SESSION=" + session)
            .build(),
        HttpResponse.BodyHandlers.ofString());
  }

  /** The answer to a session that has ended: a cookie for a session the store does not have. */
  static HttpResponse<String> ended(String base) throws Exception {
    String gone =
        Base64.getEncoder()
            .encodeToString(UUID.randomUUID().toString().getBytes(StandardCharsets.UTF_8));
    return get(base, "/api/auth/session", gone);
  }

  /** The log written since {@code before}: clean, and naming the removal. */
  static void removedCleanly(CapturedOutput output, int before, String session) {
    String since = output.getAll().substring(before);
    assertThat(since)
        .contains(REMOVED)
        .doesNotContain(" ERROR ")
        .doesNotContain("Exception")
        .doesNotContain("\tat ")
        .doesNotContain(SessionStoreIT.sessionId(session))
        .doesNotContain(SENTINEL_PASSWORD)
        .doesNotContain(ADMIN_SENTINEL_PASSWORD);
  }

  void unreadableCountsAsEnded(byte[] replacement, boolean truncate, CapturedOutput output)
      throws Exception {
    try (ConfigurableApplicationContext app =
        SessionStoreIT.start(SessionStoreIT.freshDatabase())) {
      String base = SessionStoreIT.base(app);
      String session = SessionStoreIT.signIn(base);
      byte[] bytes = replacement;
      if (truncate) {
        byte[] stored = storedContext(app, session);
        bytes = Arrays.copyOf(stored, stored.length / 2);
      }
      replaceContext(app, session, bytes);
      HttpResponse<String> expected = ended(base);
      int before = output.getAll().length();

      HttpResponse<String> response = get(base, "/api/auth/session", session);

      assertThat(response.statusCode()).isEqualTo(401);
      assertThat(response.body()).isEqualTo(expected.body());
      assertThat(rowsFor(app, session)).isZero();
      removedCleanly(output, before, session);
      assertThat(SessionStoreIT.signInResponse(base).statusCode()).isEqualTo(200);
    }
  }

  @Test
  void aSessionNamingAClassThatNoLongerExistsHasEnded(CapturedOutput output) throws Exception {
    unreadableCountsAsEnded(unknownClass(), false, output);
  }

  @Test
  void aSessionWithTruncatedSignInDataHasEnded(CapturedOutput output) throws Exception {
    unreadableCountsAsEnded(null, true, output);
  }

  @Test
  void theCsrfRouteWithAnUnreadableSessionStillAnswers(CapturedOutput output) throws Exception {
    try (ConfigurableApplicationContext app =
        SessionStoreIT.start(SessionStoreIT.freshDatabase())) {
      String base = SessionStoreIT.base(app);
      String session = SessionStoreIT.signIn(base);
      replaceContext(app, session, unknownClass());
      int before = output.getAll().length();

      HttpResponse<String> response = get(base, "/api/auth/csrf", session);

      assertThat(response.statusCode()).isEqualTo(200);
      assertThat(rowsFor(app, session)).isZero();
      removedCleanly(output, before, session);
    }
  }

  @Test
  void aRefusedSignInWithAnUnreadableSessionIsTheUsualRefusal(CapturedOutput output)
      throws Exception {
    try (ConfigurableApplicationContext app =
        SessionStoreIT.start(SessionStoreIT.freshDatabase())) {
      String base = SessionStoreIT.base(app);
      String session = SessionStoreIT.signIn(base);
      replaceContext(app, session, unknownClass());
      HttpResponse<String> usual = AdminHttp.signInResponse(base, ADMIN_USERNAME, WRONG_PASSWORD);
      // The CSRF token is fetched without the session cookie, so the session is still there for
      // the sign-in itself (plan check round 2, L-1).
      AdminHttp.Csrf csrf = AdminHttp.csrf(base);
      assertThat(rowsFor(app, session)).isEqualTo(1);
      int before = output.getAll().length();

      HttpResponse<String> response =
          HTTP.send(
              HttpRequest.newBuilder(URI.create(base + "/api/auth/session"))
                  .header("content-type", "application/json")
                  .header("cookie", "XSRF-TOKEN=" + csrf.cookie() + "; SESSION=" + session)
                  .header("X-XSRF-TOKEN", csrf.token())
                  .header(ClientAddress.HEADER, "192.0.2.78")
                  .POST(
                      HttpRequest.BodyPublishers.ofString(
                          "{\"username\":\""
                              + ADMIN_USERNAME
                              + "\",\"password\":\""
                              + WRONG_PASSWORD
                              + "\"}"))
                  .build(),
              HttpResponse.BodyHandlers.ofString());

      assertThat(response.statusCode()).isEqualTo(usual.statusCode()).isEqualTo(401);
      assertThat(response.body()).isEqualTo(usual.body());
      assertThat(rowsFor(app, session)).isZero();
      removedCleanly(output, before, session);
    }
  }
}
