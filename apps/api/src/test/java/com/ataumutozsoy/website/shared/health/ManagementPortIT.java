package com.ataumutozsoy.website.shared.health;

import static org.assertj.core.api.Assertions.assertThat;

import com.ataumutozsoy.website.support.PostgresDatabase;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Spec 0001, AC-11: health details live only on the management port, never the app port. */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "management.server.port=0")
class ManagementPortIT {

  @LocalServerPort int appPort;
  @LocalManagementPort int managementPort;

  @BeforeAll
  static void database() {
    PostgresDatabase.ensureStarted();
  }

  @Test
  void theApplicationPortServesNoHealthDetails() throws Exception {
    for (String path : new String[] {"/actuator/health", "/actuator", "/health"}) {
      HttpResponse<String> response = get(appPort, path);
      assertThat(response.statusCode()).as(path).isEqualTo(404);
      assertThat(response.body()).as(path).doesNotContain("schemaVersion").doesNotContain("\"db\"");
    }
  }

  @Test
  void theManagementPortServesTheHealthReport() throws Exception {
    HttpResponse<String> response = get(managementPort, "/actuator/health");
    assertThat(response.statusCode()).isEqualTo(200);
    assertThat(response.body()).contains("schemaVersion").contains("\"db\"");
  }

  private static HttpResponse<String> get(int port, String path) throws Exception {
    try (HttpClient client = HttpClient.newHttpClient()) {
      return client.send(
          HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).build(),
          HttpResponse.BodyHandlers.ofString());
    }
  }
}
