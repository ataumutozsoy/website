package com.ataumutozsoy.website.support;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * One PostgreSQL 17 container for the integration tests (docs/testing.md). Its coordinates are
 * published as system properties before any Spring context starts, so they reach the environment
 * the way the real DB_* variables do (RequiredEnvironmentCheck runs that early). Testcontainers'
 * Ryuk removes the container when the JVM exits (resource hygiene).
 */
public final class PostgresDatabase {

  /** A recognisable password: no log line of any test may contain it (spec 0001, AC-5). */
  public static final String SENTINEL_PASSWORD =
      "sentinel-pw-9c41e7"; // gitleaks:allow (test marker)

  public static final String DATABASE = "website";

  private static final PostgreSQLContainer CONTAINER =
      new PostgreSQLContainer("postgres:17-alpine")
          .withDatabaseName(DATABASE)
          .withUsername("website")
          .withPassword(SENTINEL_PASSWORD);

  static {
    CONTAINER.start();
    System.setProperty("DB_HOST", CONTAINER.getHost());
    System.setProperty("DB_PORT", String.valueOf(CONTAINER.getMappedPort(5432)));
    System.setProperty("DB_NAME", DATABASE);
    System.setProperty("DB_USER", CONTAINER.getUsername());
    System.setProperty("DB_PASSWORD", CONTAINER.getPassword());
  }

  private PostgresDatabase() {}

  /** Touching this class starts the container and publishes the DB_* properties. */
  public static void ensureStarted() {}

  public static String jdbcUrl(String database) {
    return "jdbc:postgresql://%s:%d/%s"
        .formatted(CONTAINER.getHost(), CONTAINER.getMappedPort(5432), database);
  }

  /** Runs SQL as the container's superuser, outside the application's pool. */
  public static void admin(String sql) {
    try (Connection c =
            DriverManager.getConnection(
                jdbcUrl("postgres"), CONTAINER.getUsername(), CONTAINER.getPassword());
        Statement s = c.createStatement()) {
      s.execute(sql);
    } catch (SQLException e) {
      throw new IllegalStateException("admin SQL failed: " + sql, e);
    }
  }
}
