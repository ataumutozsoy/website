package com.ataumutozsoy.website.shared.migration;

import static com.ataumutozsoy.website.support.PostgresDatabase.ADMIN_SENTINEL_PASSWORD;
import static com.ataumutozsoy.website.support.PostgresDatabase.SENTINEL_PASSWORD;
import static com.ataumutozsoy.website.support.PostgresDatabase.admin;
import static com.ataumutozsoy.website.support.PostgresDatabase.jdbcUrl;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ataumutozsoy.website.WebsiteApplication;
import com.ataumutozsoy.website.support.PostgresDatabase;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Spec 0001, AC-4: migrations create the schema; a mismatching schema stops startup. AC-5: neither
 * path prints the database password (the failing startup is where a config dump would show).
 */
@ExtendWith(OutputCaptureExtension.class)
class MigrationIT {

  private static final Pattern VERSION = Pattern.compile("^V(\\d+)__.*\\.sql$");

  @BeforeAll
  static void database() {
    PostgresDatabase.ensureStarted();
  }

  @Test
  void anEmptyDatabaseIsMigratedToTheLatestVersion(CapturedOutput output) throws IOException {
    admin("CREATE DATABASE empty_db");
    try (ConfigurableApplicationContext app = start("empty_db")) {
      Flyway flyway = app.getBean(Flyway.class);
      assertThat(flyway.info().current().getVersion().getVersion())
          .isEqualTo(String.valueOf(latestMigrationVersion()));
      // Spec 0007: the admin account and the stored sessions; the session tables are not JPA
      // entities, so ddl-auto: validate never sees them.
      JdbcTemplate jdbc = app.getBean(JdbcTemplate.class);
      assertThat(
              jdbc.queryForList(
                  "SELECT table_name FROM information_schema.tables WHERE table_schema = 'public'",
                  String.class))
          .contains("admin_users", "spring_session", "spring_session_attributes");
    }
    assertThat(output.getAll())
        .doesNotContain(SENTINEL_PASSWORD)
        .doesNotContain(ADMIN_SENTINEL_PASSWORD);
  }

  @Test
  void aSchemaThatDoesNotMatchTheMigrationsStopsStartup(CapturedOutput output) {
    admin("CREATE DATABASE mismatch_db");
    Flyway.configure()
        .dataSource(
            jdbcUrl("mismatch_db"),
            System.getProperty("DB_USER"),
            System.getProperty("DB_PASSWORD"))
        .locations("classpath:db/mismatch")
        .load()
        .migrate();

    assertThatThrownBy(() -> start("mismatch_db").close())
        .hasStackTraceContaining("Validate failed")
        .hasStackTraceContaining("checksum mismatch");
    assertThat(output.getAll()).contains("Validate failed").doesNotContain(SENTINEL_PASSWORD);
  }

  private static ConfigurableApplicationContext start(String database) {
    return new SpringApplication(WebsiteApplication.class)
        .run("--DB_NAME=" + database, "--server.port=0", "--management.server.port=0");
  }

  private static int latestMigrationVersion() throws IOException {
    try (Stream<Path> files = Files.list(Path.of("src/main/resources/db/migration"))) {
      return files
          .map(f -> VERSION.matcher(f.getFileName().toString()))
          .filter(Matcher::matches)
          .map(m -> Integer.parseInt(m.group(1)))
          .max(Comparator.naturalOrder())
          .orElseThrow();
    }
  }
}
