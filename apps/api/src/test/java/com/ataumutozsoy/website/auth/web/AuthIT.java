package com.ataumutozsoy.website.auth.web;

import static com.ataumutozsoy.website.support.PostgresDatabase.ADMIN_SENTINEL_PASSWORD;
import static com.ataumutozsoy.website.support.PostgresDatabase.ADMIN_USERNAME;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ataumutozsoy.website.auth.application.AuthSettings;
import com.ataumutozsoy.website.support.PostgresDatabase;
import jakarta.servlet.http.Cookie;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.config.FixedDelayTask;
import org.springframework.scheduling.config.ScheduledTask;
import org.springframework.scheduling.config.ScheduledTaskHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.json.JsonMapper;

/**
 * Spec 0007: the sign-in API and the admin API's access rules (AC-3 to AC-6, AC-8, AC-9, AC-13).
 *
 * <p>The rate limit is kept per client address for the whole context, so every test signs in from
 * addresses of its own ({@link #address()}).
 */
@ExtendWith(OutputCaptureExtension.class)
@SpringBootTest
@AutoConfigureMockMvc
class AuthIT {

  private static final JsonMapper JSON = new JsonMapper();
  private static final AtomicInteger NEXT_ADDRESS = new AtomicInteger(1);
  private static final String WRONG_PASSWORD = "wrong-password-0b5e2c77";

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired ApplicationContext context;

  @BeforeAll
  static void database() {
    PostgresDatabase.ensureStarted();
  }

  // --- helpers -------------------------------------------------------------------------------

  /** A client address no other test uses (TEST-NET-2, then TEST-NET-3). */
  static String address() {
    int n = NEXT_ADDRESS.getAndIncrement();
    return n < 255 ? "198.51.100." + n : "203.0.113." + (n - 254);
  }

  record Csrf(String token, Cookie cookie) {}

  /** The Set-Cookie header for a cookie name, as sent. */
  static Optional<String> setCookie(MvcResult result, String name) {
    return result.getResponse().getHeaders(HttpHeaders.SET_COOKIE).stream()
        .filter(value -> value.startsWith(name + "="))
        .reduce((first, last) -> last);
  }

  static Cookie cookie(MvcResult result, String name) {
    String value = setCookie(result, name).orElseThrow();
    return new Cookie(name, value.substring(name.length() + 1, value.indexOf(';')));
  }

  Csrf csrf() throws Exception {
    MvcResult result = mvc.perform(get("/api/auth/csrf")).andExpect(status().isOk()).andReturn();
    String token = JSON.readTree(result.getResponse().getContentAsString()).get("token").asString();
    return new Csrf(token, cookie(result, "XSRF-TOKEN"));
  }

  static String body(String username, String password) {
    return JSON.writeValueAsString(java.util.Map.of("username", username, "password", password));
  }

  MockHttpServletRequestBuilder signInRequest(
      String username, String password, String address, Csrf csrf, Cookie... more) {
    List<Cookie> cookies = new ArrayList<>(Arrays.asList(more));
    cookies.add(csrf.cookie());
    MockHttpServletRequestBuilder request =
        post("/api/auth/session")
            .contentType(MediaType.APPLICATION_JSON)
            .content(body(username, password))
            .header("X-XSRF-TOKEN", csrf.token())
            .cookie(cookies.toArray(Cookie[]::new));
    return address == null ? request : request.header(ClientAddress.HEADER, address);
  }

  MvcResult signIn(String username, String password, String address, Cookie... more)
      throws Exception {
    return mvc.perform(signInRequest(username, password, address, csrf(), more)).andReturn();
  }

  /** Signs the admin in and returns the session cookie. */
  Cookie signedIn() throws Exception {
    MvcResult result = signIn(ADMIN_USERNAME, ADMIN_SENTINEL_PASSWORD, address());
    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    return cookie(result, "SESSION");
  }

  int sessionRows() {
    return jdbc.queryForObject("SELECT count(*) FROM spring_session", Integer.class);
  }

  // --- AC-6, AC-9: access rules --------------------------------------------------------------

  @Test
  void theAdminApiIsDeniedWithoutASession() throws Exception {
    for (String path : new String[] {"/api/admin", "/api/admin/anything", "/api/admin/a/b"}) {
      mvc.perform(get(path))
          .andExpect(status().isUnauthorized())
          .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
          .andExpect(jsonPath("$.status").value(401))
          .andExpect(jsonPath("$.trace").doesNotExist())
          .andExpect(header().string("X-Robots-Tag", "noindex"));
    }
    mvc.perform(get("/api/auth/session")).andExpect(status().isUnauthorized());
  }

  @Test
  void aStateChangingRequestWithoutACsrfTokenIsRefusedEvenWithASession() throws Exception {
    // CSRF is checked before authorization (plan A-3): no token gives 403, session or not.
    mvc.perform(post("/api/admin/anything"))
        .andExpect(status().isForbidden())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.status").value(403));
    mvc.perform(
            post("/api/auth/session")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(ADMIN_USERNAME, ADMIN_SENTINEL_PASSWORD))
                .header(ClientAddress.HEADER, address()))
        .andExpect(status().isForbidden());

    Cookie session = signedIn();
    mvc.perform(delete("/api/auth/session").cookie(session))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.status").value(403));
    mvc.perform(post("/api/admin/anything").cookie(session)).andExpect(status().isForbidden());
    // The session is still there: the refused sign-out ended nothing.
    mvc.perform(get("/api/auth/session").cookie(session)).andExpect(status().isOk());
  }

  @Test
  void aValidTokenWithoutASessionIsUnauthorized() throws Exception {
    Csrf csrf = csrf();
    mvc.perform(
            delete("/api/auth/session").cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token()))
        .andExpect(status().isUnauthorized());
    mvc.perform(
            post("/api/admin/anything").cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token()))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void pathsOutsideTheApiAreLeftToTheDispatcher() throws Exception {
    mvc.perform(get("/does-not-exist")).andExpect(status().isNotFound());
  }

  @Test
  void anUnknownAdminPathIsAProblemDetails404WhenSignedIn() throws Exception {
    mvc.perform(get("/api/admin/nothing-here").cookie(signedIn()))
        .andExpect(status().isNotFound())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.status").value(404))
        .andExpect(jsonPath("$.trace").doesNotExist())
        .andExpect(header().string("X-Robots-Tag", "noindex"));
  }

  // --- AC-3: sign-in and the session ---------------------------------------------------------

  @Test
  void correctCredentialsStartASessionWithStrictCookies() throws Exception {
    MvcResult result = signIn(ADMIN_USERNAME, ADMIN_SENTINEL_PASSWORD, address());

    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertThat(JSON.readTree(result.getResponse().getContentAsString()).get("username").asString())
        .isEqualTo(ADMIN_USERNAME);
    assertThat(result.getResponse().getHeader("X-Robots-Tag")).isEqualTo("noindex");
    assertThat(setCookie(result, "SESSION").orElseThrow())
        .contains("HttpOnly")
        .contains("Secure")
        .containsIgnoringCase("SameSite=Strict");

    mvc.perform(get("/api/auth/session").cookie(cookie(result, "SESSION")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.username").value(ADMIN_USERNAME));
  }

  @Test
  void theCsrfTokenStoresNoSession() throws Exception {
    MvcResult result = mvc.perform(get("/api/auth/csrf")).andReturn();

    assertThat(setCookie(result, "XSRF-TOKEN")).isPresent(); // flags: SessionStoreIT, real HTTP
    assertThat(setCookie(result, "SESSION")).isEmpty();
  }

  @Test
  void aSessionIdIssuedBeforeSignInIsNotValidAfterIt() throws Exception {
    Cookie before = signedIn();

    MvcResult again = signIn(ADMIN_USERNAME, ADMIN_SENTINEL_PASSWORD, address(), before);
    Cookie after = cookie(again, "SESSION");

    assertThat(after.getValue()).isNotEqualTo(before.getValue());
    mvc.perform(get("/api/auth/session").cookie(before)).andExpect(status().isUnauthorized());
    mvc.perform(get("/api/auth/session").cookie(after)).andExpect(status().isOk());
  }

  @Test
  void anonymousRequestsStoreNoSession() throws Exception {
    int before = sessionRows();

    mvc.perform(get("/api/auth/session")).andExpect(status().isUnauthorized());
    mvc.perform(get("/api/admin/anything")).andExpect(status().isUnauthorized());
    mvc.perform(get("/api/auth/csrf")).andExpect(status().isOk());
    signIn(ADMIN_USERNAME, WRONG_PASSWORD, address());

    assertThat(sessionRows()).isEqualTo(before);
  }

  // --- AC-4: wrong credentials and field rules -----------------------------------------------

  @Test
  void anUnknownUsernameAndAWrongPasswordGetTheSameAnswer() throws Exception {
    MvcResult wrongPassword = signIn(ADMIN_USERNAME, WRONG_PASSWORD, address());
    MvcResult unknownUser = signIn("nobody-at-all", WRONG_PASSWORD, address());

    for (MvcResult result : List.of(wrongPassword, unknownUser)) {
      assertThat(result.getResponse().getStatus()).isEqualTo(401);
      assertThat(result.getResponse().getContentType())
          .startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
      assertThat(setCookie(result, "SESSION")).isEmpty();
    }
    assertThat(unknownUser.getResponse().getContentAsString())
        .isEqualTo(wrongPassword.getResponse().getContentAsString());
  }

  @Test
  void theTwoRefusalsTakeComparableTime() throws Exception {
    for (int i = 0; i < 3; i++) { // warm-up
      signIn(ADMIN_USERNAME, WRONG_PASSWORD, address());
      signIn("nobody-warm-up", WRONG_PASSWORD, address());
    }
    List<Long> wrongPassword = new ArrayList<>();
    List<Long> unknownUser = new ArrayList<>();
    for (int i = 0; i < 20; i++) {
      wrongPassword.add(timed(ADMIN_USERNAME));
      unknownUser.add(timed("nobody-" + i));
    }

    double a = median(wrongPassword);
    double b = median(unknownUser);
    // On stderr, which quiet Gradle runs still show: Build evidence keeps the spread (R-03).
    System.err.printf(
        "AC-4 timing medians: wrong password %.1f ms, unknown user %.1f ms, gap %.1f %%%n",
        a, b, 100 * Math.abs(a - b) / Math.max(a, b));
    assertThat(Math.abs(a - b) / Math.max(a, b)).isLessThanOrEqualTo(0.25);
  }

  private long timed(String username) throws Exception {
    Csrf csrf = csrf();
    long start = System.nanoTime();
    mvc.perform(signInRequest(username, WRONG_PASSWORD, address(), csrf))
        .andExpect(status().isUnauthorized());
    return (System.nanoTime() - start) / 1_000;
  }

  private static double median(List<Long> micros) {
    List<Long> sorted = micros.stream().sorted().toList();
    return (sorted.get(sorted.size() / 2 - 1) + sorted.get(sorted.size() / 2)) / 2000.0;
  }

  @Test
  void emptyAndOverLongFieldsAreRefusedOnTheirFieldWithoutTheValue(CapturedOutput output)
      throws Exception {
    String tooLong = ADMIN_SENTINEL_PASSWORD.repeat(6); // 156 characters
    MvcResult result = signIn("", tooLong, address());

    assertThat(result.getResponse().getStatus()).isEqualTo(400);
    String problem = result.getResponse().getContentAsString();
    assertThat(result.getResponse().getContentType())
        .startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    assertThat(problem)
        .contains("\"field\":\"username\"")
        .contains("Enter your username")
        .contains("\"field\":\"password\"")
        .contains("Password must be 128 characters or fewer")
        .doesNotContain(ADMIN_SENTINEL_PASSWORD)
        .doesNotContain("rejectedValue");

    mvc.perform(signInRequest("u".repeat(65), "x", address(), csrf()))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].field").value("username"))
        .andExpect(
            jsonPath("$.errors[0].message").value("Username must be 64 characters or fewer"));

    assertThat(output.getAll())
        .doesNotContain(ADMIN_SENTINEL_PASSWORD)
        .doesNotContain("Sign-in failure"); // refused before any credential check
  }

  @Test
  void aReturnToAddressIsIgnored() throws Exception {
    MvcResult result =
        mvc.perform(
                signInRequest(ADMIN_USERNAME, ADMIN_SENTINEL_PASSWORD, address(), csrf())
                    .queryParam("returnTo", "https://evil.example/")
                    .queryParam("redirect", "//evil.example"))
            .andReturn();

    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertThat(result.getResponse().getHeader(HttpHeaders.LOCATION)).isNull();
    assertThat(result.getResponse().getContentAsString()).doesNotContain("evil");
  }

  @Test
  void aSignInWithoutAClientAddressIsRefused() throws Exception {
    MvcResult result = signIn(ADMIN_USERNAME, ADMIN_SENTINEL_PASSWORD, null);

    assertThat(result.getResponse().getStatus()).isEqualTo(400);
    assertThat(result.getResponse().getContentAsString()).doesNotContain("errors");
    assertThat(setCookie(result, "SESSION")).isEmpty();
  }

  // --- AC-5: rate limit ----------------------------------------------------------------------

  @Test
  void failedAttemptsAreSweptOncePerRateLimitWindow() {
    // Spec 0015, CB-2: a periodic sweep, at least once per window.
    Duration window = context.getBean(AuthSettings.class).rateLimit().window();
    List<Duration> fixedDelays =
        context.getBeansOfType(ScheduledTaskHolder.class).values().stream()
            .flatMap(holder -> holder.getScheduledTasks().stream())
            .map(ScheduledTask::getTask)
            .filter(FixedDelayTask.class::isInstance)
            .map(task -> ((FixedDelayTask) task).getIntervalDuration())
            .toList();
    assertThat(fixedDelays).contains(window);
  }

  @Test
  void theSixthFailureIsBlockedEvenWithCorrectCredentials() throws Exception {
    String blocked = address();
    for (int i = 0; i < 5; i++) {
      assertThat(signIn(ADMIN_USERNAME, WRONG_PASSWORD, blocked).getResponse().getStatus())
          .isEqualTo(401);
    }

    MvcResult result = signIn(ADMIN_USERNAME, ADMIN_SENTINEL_PASSWORD, blocked);

    assertThat(result.getResponse().getStatus()).isEqualTo(429);
    assertThat(result.getResponse().getContentType())
        .startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    int retryAfter = Integer.parseInt(result.getResponse().getHeader(HttpHeaders.RETRY_AFTER));
    assertThat(retryAfter).isBetween(840, 900);
    assertThat(JSON.readTree(result.getResponse().getContentAsString()).get("detail").asString())
        .isEqualTo("Too many attempts. Try again in 15 minutes.");
    assertThat(setCookie(result, "SESSION")).isEmpty();

    // A forwarding header the client sent changes nothing.
    MvcResult forwarded =
        mvc.perform(
                signInRequest(ADMIN_USERNAME, ADMIN_SENTINEL_PASSWORD, blocked, csrf())
                    .header("X-Forwarded-For", address()))
            .andReturn();
    assertThat(forwarded.getResponse().getStatus()).isEqualTo(429);

    // Another address still signs in.
    assertThat(signIn(ADMIN_USERNAME, ADMIN_SENTINEL_PASSWORD, address()).getResponse().getStatus())
        .isEqualTo(200);
  }

  @Test
  void aSuccessClearsTheCount() throws Exception {
    String home = address();
    for (int i = 0; i < 4; i++) {
      signIn(ADMIN_USERNAME, WRONG_PASSWORD, home);
    }
    assertThat(signIn(ADMIN_USERNAME, ADMIN_SENTINEL_PASSWORD, home).getResponse().getStatus())
        .isEqualTo(200);

    for (int i = 0; i < 5; i++) {
      assertThat(signIn(ADMIN_USERNAME, WRONG_PASSWORD, home).getResponse().getStatus())
          .isEqualTo(401);
    }
    assertThat(signIn(ADMIN_USERNAME, WRONG_PASSWORD, home).getResponse().getStatus())
        .isEqualTo(429);
  }

  // --- AC-8: sign-out ------------------------------------------------------------------------

  @Test
  void signOutEndsTheSessionOnTheServer() throws Exception {
    Cookie session = signedIn();
    Csrf csrf = csrf();

    mvc.perform(
            delete("/api/auth/session")
                .cookie(session, csrf.cookie())
                .header("X-XSRF-TOKEN", csrf.token()))
        .andExpect(status().isNoContent());

    mvc.perform(get("/api/auth/session").cookie(session)).andExpect(status().isUnauthorized());
    mvc.perform(get("/api/admin/anything").cookie(session)).andExpect(status().isUnauthorized());
  }

  // --- AC-13: the sign-in log ----------------------------------------------------------------

  @Test
  void eachOutcomeWritesOneLineWithoutThePasswordOrAFailedUsername(CapturedOutput output)
      throws Exception {
    String success = address();
    String failure = address();
    String unknownName = "intruder-name-6f1e";
    signIn(ADMIN_USERNAME, ADMIN_SENTINEL_PASSWORD, success);
    for (int i = 0; i < 5; i++) {
      signIn(unknownName, WRONG_PASSWORD, failure);
    }
    signIn(unknownName, WRONG_PASSWORD, failure);

    String log = output.getAll();
    assertThat(log.lines().filter(l -> l.contains("Sign-in success") && l.contains(success)))
        .singleElement()
        .satisfies(line -> assertThat(line).contains("username=" + ADMIN_USERNAME, "at="));
    assertThat(log.lines().filter(l -> l.contains("Sign-in failure") && l.contains(failure)))
        .hasSize(5)
        .allSatisfy(line -> assertThat(line).contains("at="));
    assertThat(log.lines().filter(l -> l.contains("Sign-in blocked") && l.contains(failure)))
        .hasSize(1);
    assertThat(log)
        .doesNotContain(unknownName)
        .doesNotContain(ADMIN_SENTINEL_PASSWORD)
        .doesNotContain(WRONG_PASSWORD)
        .doesNotContain("generated security password");
  }
}
