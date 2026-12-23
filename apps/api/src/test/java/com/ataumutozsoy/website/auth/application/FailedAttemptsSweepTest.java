package com.ataumutozsoy.website.auth.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.ataumutozsoy.website.auth.domain.FailedAttempts;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.config.IntervalTask;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;

/** Spec 0015, CB-2: the registered task sweeps, once per rate-limit window (plan check, I-2). */
class FailedAttemptsSweepTest {

  static final Duration WINDOW = Duration.ofMinutes(15);

  static final class TestClock extends Clock {
    Instant now = Instant.parse("2026-12-23T10:00:00Z");

    @Override
    public Instant instant() {
      return now;
    }

    @Override
    public ZoneId getZone() {
      return ZoneId.of("UTC");
    }

    @Override
    public Clock withZone(ZoneId zone) {
      return this;
    }
  }

  @Test
  void theRegisteredTaskSweepsOncePerWindow() {
    TestClock clock = new TestClock();
    FailedAttempts attempts = new FailedAttempts(5, WINDOW, clock);
    attempts.reserve("192.0.2.10");
    attempts.confirmFailure("192.0.2.10");
    ScheduledTaskRegistrar registrar = new ScheduledTaskRegistrar();

    new FailedAttemptsSweep(
            attempts, new AuthSettings(Duration.ofHours(8), new AuthSettings.RateLimit(5, WINDOW)))
        .configureTasks(registrar);

    assertThat(registrar.getFixedDelayTaskList()).hasSize(1);
    IntervalTask task = registrar.getFixedDelayTaskList().getFirst();
    assertThat(task.getIntervalDuration()).isEqualTo(WINDOW);

    task.getRunnable().run();
    assertThat(attempts.trackedAddresses()).isEqualTo(1); // the failure is still in the window

    clock.now = clock.now.plus(WINDOW).plusSeconds(1);
    task.getRunnable().run();
    assertThat(attempts.trackedAddresses()).isZero();
  }
}
