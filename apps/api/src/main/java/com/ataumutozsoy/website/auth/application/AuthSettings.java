package com.ataumutozsoy.website.auth.application;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Sign-in limits (spec 0007, R-3, R-4; docs/security.md). */
@ConfigurationProperties("app.auth")
public record AuthSettings(Duration absoluteTimeout, RateLimit rateLimit) {

  public record RateLimit(int attempts, Duration window) {}
}
