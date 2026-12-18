package com.ataumutozsoy.website.shared.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ataumutozsoy.website.WebsiteApplication;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/** Spec 0001, AC-5: a missing secret stops startup, naming it, never printing secret values. */
@ExtendWith(OutputCaptureExtension.class)
class MissingSecretTest {

  static final String SENTINEL_USER = "sentinel-user-7f3a";

  @Test
  void missingDatabasePasswordStopsStartupNamingTheVariable(CapturedOutput output) {
    SpringApplication app = new SpringApplication(WebsiteApplication.class);

    assertThatThrownBy(() ->
            app.run(
                "--DB_HOST=127.0.0.1",
                "--DB_PORT=1",
                "--DB_NAME=website",
                "--DB_USER=" + SENTINEL_USER,
                // Explicitly blank: arguments outrank the OS environment, so a DB_PASSWORD
                // exported in the developer's shell cannot make the test pass or fail (L-2).
                "--DB_PASSWORD=",
                "--server.port=0",
                "--management.server.port=0"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("DB_PASSWORD")
        .hasMessageNotContaining("DB_NAME")
        .hasMessageNotContaining("DB_USER");

    assertThat(output.getAll()).contains("DB_PASSWORD");
    assertThat(output.getAll()).doesNotContain(SENTINEL_USER);
  }
}
