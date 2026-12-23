package com.ataumutozsoy.website.shared.health;

import static com.ataumutozsoy.website.support.PostgresDatabase.SENTINEL_PASSWORD;
import static org.assertj.core.api.Assertions.assertThat;

import com.ataumutozsoy.website.support.PostgresDatabase;
import com.zaxxer.hikari.HikariDataSource;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.Connection;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.test.annotation.DirtiesContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Spec 0014: the database health check no longer uses the application's pool (CB-1), and the pool
 * has its normal timeouts again (CB-2).
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {"management.server.port=0", "test.context=database-health"})
// This class holds every pool connection: its context is never shared (R-03).
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class DatabaseHealthIT {

  /** The web gives up after 2 s (api-status.ts); leave margin for the HTTP round trip. */
  private static final Duration BUDGET = Duration.ofMillis(1500);

  private static final JsonMapper JSON = new JsonMapper();

  @LocalManagementPort int managementPort;

  @Autowired DataSource dataSource;

  @BeforeAll
  static void database() {
    PostgresDatabase.ensureStarted();
  }

  @Test
  void healthAnswersUpWithinTheBudgetWhileEveryPoolConnectionIsInUse() throws Exception {
    HikariDataSource pool = (HikariDataSource) dataSource;
    assertThat(get("/actuator").statusCode()).isEqualTo(200); // warm the management servlet
    List<Connection> held = new ArrayList<>();
    try {
      for (int i = 0; i < pool.getMaximumPoolSize(); i++) {
        held.add(pool.getConnection());
      }

      long started = System.nanoTime();
      HttpResponse<String> health = get("/actuator/health");
      Duration took = Duration.ofNanos(System.nanoTime() - started);

      assertThat(health.statusCode()).isEqualTo(200);
      JsonNode report = JSON.readTree(health.body());
      assertThat(report.at("/components/db/status").asString()).isEqualTo("UP");
      assertThat(took).isLessThan(BUDGET);
      assertThat(health.body()).doesNotContain(SENTINEL_PASSWORD);
    } finally {
      for (Connection connection : held) {
        connection.close();
      }
    }
  }

  @Test
  void thePoolHasItsNormalTimeoutsAgain() {
    HikariDataSource pool = (HikariDataSource) dataSource;
    assertThat(pool.getConnectionTimeout()).isEqualTo(30_000);
    assertThat(pool.getValidationTimeout()).isEqualTo(5_000);
  }

  private HttpResponse<String> get(String path) throws Exception {
    try (HttpClient client = HttpClient.newHttpClient()) {
      return client.send(
          HttpRequest.newBuilder(URI.create("http://localhost:" + managementPort + path)).build(),
          HttpResponse.BodyHandlers.ofString());
    }
  }
}
