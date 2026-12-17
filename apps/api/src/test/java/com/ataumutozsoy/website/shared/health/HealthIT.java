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

/** Spec 0001: AC-1 (API side), AC-2, AC-5 (no secret in logs). */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "management.server.port=0")
@ExtendWith(OutputCaptureExtension.class)
// This class cuts the database off: its context (and connection pool) is never shared (R-03).
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class HealthIT {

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
    // Drop the connections the outage killed, so the next test starts from a known state.
    ((HikariDataSource) dataSource).getHikariPoolMXBean().softEvictConnections();
  }

  @Test
  void reportsVersionDatabaseUpAndSchemaVersion(CapturedOutput output) throws Exception {
    HttpResponse<String> health = health();

    assertThat(health.statusCode()).isEqualTo(200);
    JsonNode report = JSON.readTree(health.body());
    assertThat(report.at("/status").asString()).isEqualTo("UP");
    assertThat(report.at("/components/db/status").asString()).isEqualTo("UP");
    assertThat(report.at("/components/app/details/version").asString()).isEqualTo("0.1.0");
    assertThat(report.at("/components/app/details/schemaVersion").asString()).isEqualTo("1");
    assertThat(report.at("/components/diskSpace").isMissingNode()).isTrue();
    assertThat(output.getAll()).doesNotContain(SENTINEL_PASSWORD);
  }

  @Test
  void reportsDatabaseDownWith503WhenTheDatabaseIsUnreachable(CapturedOutput output)
      throws Exception {
    admin("ALTER DATABASE " + DATABASE + " ALLOW_CONNECTIONS false");
    admin(
        "SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE datname = '"
            + DATABASE
            + "'");

    HttpResponse<String> health = health();

    assertThat(health.statusCode()).isEqualTo(503);
    JsonNode report = JSON.readTree(health.body());
    assertThat(report.at("/status").asString()).isEqualTo("DOWN");
    assertThat(report.at("/components/db/status").asString()).isEqualTo("DOWN");
    assertThat(report.at("/components/app/details/version").asString()).isEqualTo("0.1.0");
    assertThat(output.getAll()).doesNotContain(SENTINEL_PASSWORD);
  }

  private HttpResponse<String> health() throws Exception {
    try (HttpClient client = HttpClient.newHttpClient()) {
      return client.send(
          HttpRequest.newBuilder(
                  URI.create("http://localhost:" + managementPort + "/actuator/health"))
              .build(),
          HttpResponse.BodyHandlers.ofString());
    }
  }
}
