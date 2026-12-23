package com.ataumutozsoy.website.shared.health;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;
import org.springframework.stereotype.Component;

/**
 * The "db" health component (spec 0014, CB-1). It bounds itself instead of borrowing from the
 * application's pool, so that pool can keep its normal timeouts (CB-2) while the status page still
 * answers within the web's 2 s budget with the database down (spec 0001, AC-2).
 *
 * <p>It owns a private pool of at most 2 connections, so a public /status render can never open
 * more database backends than that. Every call checks the borrowed connection explicitly with a 500
 * ms network bound: Hikari skips its own validation for a connection used in the last 500 ms, so
 * the borrow alone could hand out a connection killed a moment ago. Worst case about 1 s: a borrow
 * gives up after 500 ms (or after Hikari's own 1 s check of a stale idle connection), and a fast
 * borrow is followed by at most 500 ms of check.
 *
 * <p>The bean name {@code dbHealthIndicator} makes Spring's pool-based "db" indicator back off.
 */
@Component("dbHealthIndicator")
public class DatabaseHealthIndicator implements HealthIndicator, DisposableBean {

  private static final int CHECK_TIMEOUT_MS = 500;

  private final HikariDataSource pool;

  public DatabaseHealthIndicator(JdbcConnectionDetails database) {
    HikariConfig config = new HikariConfig();
    config.setPoolName("db-health");
    config.setJdbcUrl(database.getJdbcUrl());
    config.setUsername(database.getUsername());
    config.setPassword(database.getPassword());
    config.setMaximumPoolSize(2);
    config.setMinimumIdle(0);
    config.setConnectionTimeout(500);
    config.setValidationTimeout(500);
    config.setInitializationFailTimeout(-1); // starts with the database down
    // pgjdbc, in seconds: no driver thread or socket stays blocked against a silent server.
    config.addDataSourceProperty("loginTimeout", 1);
    config.addDataSourceProperty("connectTimeout", 1);
    config.addDataSourceProperty("socketTimeout", 2);
    this.pool = new HikariDataSource(config);
  }

  @Override
  public Health health() {
    try (Connection connection = pool.getConnection()) {
      try {
        // pgjdbc only reads the value as its socket timeout; nothing runs on the executor.
        connection.setNetworkTimeout(Runnable::run, CHECK_TIMEOUT_MS);
        try (Statement statement = connection.createStatement()) {
          statement.execute("SELECT 1");
        }
        return Health.up().withDetail("database", "PostgreSQL").build();
      } catch (SQLException broken) {
        pool.evictConnection(connection);
        throw broken;
      }
    } catch (SQLException unreachable) {
      return Health.down(unreachable).build();
    }
  }

  @Override
  public void destroy() {
    pool.close();
  }
}
