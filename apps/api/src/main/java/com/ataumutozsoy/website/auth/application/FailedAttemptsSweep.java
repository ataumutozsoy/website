package com.ataumutozsoy.website.auth.application;

import com.ataumutozsoy.website.auth.domain.FailedAttempts;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;

/**
 * Sweeps the sign-in rate limit's memory once per window (spec 0015, CB-2), read from the same
 * setting as the limit. Spring Session schedules its own cleanup on a scheduler of its own, so this
 * is the only task on Boot's scheduler (plan check round 1, I-1).
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
public class FailedAttemptsSweep implements SchedulingConfigurer {

  private final FailedAttempts attempts;
  private final AuthSettings settings;

  public FailedAttemptsSweep(FailedAttempts attempts, AuthSettings settings) {
    this.attempts = attempts;
    this.settings = settings;
  }

  @Override
  public void configureTasks(ScheduledTaskRegistrar registrar) {
    registrar.addFixedDelayTask(attempts::sweep, settings.rateLimit().window());
  }
}
