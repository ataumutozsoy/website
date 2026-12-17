package com.ataumutozsoy.website.shared.health;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.boot.info.BuildProperties;
import org.springframework.stereotype.Component;

/**
 * The "app" health component: the API version (from the build, never hand-written) and the applied
 * schema version (from Flyway). The database state itself is the standard "db" component. Reachable
 * only on the management port, inside the stack (spec 0001, AC-11).
 */
@Component("app")
public class AppHealthIndicator implements HealthIndicator {

  private final ObjectProvider<BuildProperties> buildProperties;
  private final Flyway flyway;

  /**
   * Migrations run only at startup, so the applied version cannot change while the process runs:
   * read it once, then answer without a database round trip. That keeps the health report within
   * the web's 2 s budget while the database is down (spec 0001, AC-2).
   */
  private final AtomicReference<String> appliedSchemaVersion = new AtomicReference<>();

  public AppHealthIndicator(ObjectProvider<BuildProperties> buildProperties, Flyway flyway) {
    this.buildProperties = buildProperties;
    this.flyway = flyway;
  }

  @Override
  public Health health() {
    String version =
        Optional.ofNullable(buildProperties.getIfAvailable())
            .map(BuildProperties::getVersion)
            .orElse("unknown");
    Health.Builder health = Health.up().withDetail("version", version);
    // Absent while the database is unreachable: the front end then shows "unknown".
    schemaVersion().ifPresent(v -> health.withDetail("schemaVersion", v));
    return health.build();
  }

  private Optional<String> schemaVersion() {
    String known = appliedSchemaVersion.get();
    if (known != null) {
      return Optional.of(known);
    }
    try {
      MigrationInfo current = flyway.info().current();
      Optional<String> version =
          Optional.ofNullable(current).map(info -> info.getVersion().getVersion());
      version.ifPresent(appliedSchemaVersion::set);
      return version;
    } catch (RuntimeException databaseUnreachable) {
      // The "db" component reports the outage; here the version is simply unknown.
      return Optional.empty();
    }
  }
}
