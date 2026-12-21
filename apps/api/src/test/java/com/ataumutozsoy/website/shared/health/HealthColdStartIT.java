package com.ataumutozsoy.website.shared.health;

import static com.ataumutozsoy.website.support.PostgresDatabase.DATABASE;
import static com.ataumutozsoy.website.support.PostgresDatabase.SENTINEL_PASSWORD;
import static com.ataumutozsoy.website.support.PostgresDatabase.admin;
import static org.assertj.core.api.Assertions.assertThat;

import com.ataumutozsoy.website.support.PostgresDatabase;
import com.zaxxer.hikari.HikariDataSource;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.test.annotation.DirtiesContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Spec 0001, AC-2 (review round 1, M-1): the database goes down right after the API started, before
 * any health call. The report must still carry the schema version (read at startup, no database
 * round trip) and answer within the web's 2 s budget.
 *
 * <p>The context key is unique ({@code test.context}): Spring caches test contexts by
 * configuration, and a context another class already used has the schema version cached through the
 * health path, which would hide a missing startup read (review round 2, M-1).
 *
 * <p>The management servlet is warmed first with a request that never touches the database: the
 * very first HTTP request pays a one-off JVM warm-up (0.4-1.5 s on a loaded 8 GB machine) that has
 * nothing to do with the outage and made a wall-clock assertion flaky (R-03). The cold first visit
 * on the real stack is measured by {@code infra/smoke.sh} (review round 2, L-1).
 */
@ExtendWith(OutputCaptureExtension.class)
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {"management.server.port=0", "test.context=health-cold-start"})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class HealthColdStartIT {

  /** The web gives up after 2 s (api-status.ts); leave margin for the HTTP round trip. */
  private static final Duration BUDGET = Duration.ofMillis(1500);

  private static final JsonMapper JSON = new JsonMapper();

  @LocalManagementPort int managementPort;

  @Autowired DataSource dataSource;

  @BeforeAll
  static void database() {
    PostgresDatabase.ensureStarted();
  }

  @AfterEach
  void reopenDatabase() {
    admin("ALTER DATABASE " + DATABASE + " ALLOW_CONNECTIONS true");
    ((HikariDataSource) dataSource).getHikariPoolMXBean().softEvictConnections();
  }

  @Test
  void firstHealthCallWithTheDatabaseDownAnswersWithinTheBudget(CapturedOutput output)
      throws Exception {
    assertThat(get("/actuator").statusCode()).isEqualTo(200);

    admin("ALTER DATABASE " + DATABASE + " ALLOW_CONNECTIONS false");
    admin(
        "SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE datname = '"
            + DATABASE
            + "'");

    long started = System.nanoTime();
    HttpResponse<String> health = get("/actuator/health");
    Duration took = Duration.ofNanos(System.nanoTime() - started);

    assertThat(health.statusCode()).isEqualTo(503);
    JsonNode report = JSON.readTree(health.body());
    assertThat(report.at("/components/db/status").asString()).isEqualTo("DOWN");
    assertThat(report.at("/components/app/details/schemaVersion").asString()).isEqualTo("2");
    assertThat(took).isLessThan(BUDGET);
    assertThat(output.getAll()).doesNotContain(SENTINEL_PASSWORD);
  }

  private HttpResponse<String> get(String path) throws Exception {
    try (HttpClient client = HttpClient.newHttpClient()) {
      return client.send(
          HttpRequest.newBuilder(URI.create("http://localhost:" + managementPort + path)).build(),
          HttpResponse.BodyHandlers.ofString());
    }
  }
}
