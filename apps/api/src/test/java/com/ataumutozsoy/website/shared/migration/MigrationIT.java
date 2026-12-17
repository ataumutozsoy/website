package com.ataumutozsoy.website.shared.migration;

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
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;

/** Spec 0001, AC-4: migrations create the schema; a mismatching schema stops startup. */
class MigrationIT {

  private static final Pattern VERSION = Pattern.compile("^V(\\d+)__.*\\.sql$");

  @BeforeAll
  static void database() {
    PostgresDatabase.ensureStarted();
  }

  @Test
  void anEmptyDatabaseIsMigratedToTheLatestVersion() throws IOException {
    admin("CREATE DATABASE empty_db");
    try (ConfigurableApplicationContext app = start("empty_db")) {
      Flyway flyway = app.getBean(Flyway.class);
      assertThat(flyway.info().current().getVersion().getVersion())
          .isEqualTo(String.valueOf(latestMigrationVersion()));
    }
  }

  @Test
  void aSchemaThatDoesNotMatchTheMigrationsStopsStartup() {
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
