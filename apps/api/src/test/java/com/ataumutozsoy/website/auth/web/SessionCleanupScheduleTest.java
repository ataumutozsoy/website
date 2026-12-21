package com.ataumutozsoy.website.auth.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.boot.session.jdbc.autoconfigure.JdbcSessionProperties;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.scheduling.support.CronExpression;

/**
 * Spec 0007, AC-7 (R-4): ended sessions are gone from storage within an hour, so the session
 * store's cleanup, as configured, runs at least once an hour around the clock (VERIFY round 2,
 * M-1). {@link SessionStoreIT} proves what one cleanup deletes; this proves how often it runs.
 */
class SessionCleanupScheduleTest {

  private static final Duration WITHIN = Duration.ofHours(1);

  static String configuredCleanupCron() throws Exception {
    StandardEnvironment environment = new StandardEnvironment();
    environment
        .getPropertySources()
        .remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
    environment
        .getPropertySources()
        .remove(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME);
    new YamlPropertySourceLoader()
        .load("application.yml", new ClassPathResource("application.yml"))
        .forEach(source -> environment.getPropertySources().addLast(source));
    JdbcSessionProperties properties =
        new Binder(ConfigurationPropertySources.get(environment))
            .bind("spring.session.jdbc", JdbcSessionProperties.class)
            .orElseGet(JdbcSessionProperties::new);
    return properties.getCleanupCron();
  }

  @Test
  void theCleanupRunsAtLeastHourlyThroughAWholeWeek() throws Exception {
    CronExpression cron = CronExpression.parse(configuredCleanupCron());

    LocalDateTime start = LocalDateTime.of(2026, 12, 21, 0, 0);
    LocalDateTime previous = start;
    while (previous.isBefore(start.plusDays(7))) {
      LocalDateTime next = cron.next(previous);
      assertThat(next).as("a cleanup after %s", previous).isNotNull();
      assertThat(Duration.between(previous, next))
          .as("gap after %s", previous)
          .isLessThanOrEqualTo(WITHIN);
      previous = next;
    }
  }
}
