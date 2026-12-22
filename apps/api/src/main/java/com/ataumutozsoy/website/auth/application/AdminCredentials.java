package com.ataumutozsoy.website.auth.application;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The admin's configured username and password (spec 0007, R-1), from {@code ADMIN_USERNAME} and
 * {@code ADMIN_PASSWORD}. A blank value counts as unset (plan check round 1, L-2). {@link
 * #toString()} never shows the password.
 */
@ConfigurationProperties("app.admin")
public record AdminCredentials(String username, String password) {

  public String configuredUsername() {
    return blankToNull(username);
  }

  public String configuredPassword() {
    return blankToNull(password);
  }

  private static String blankToNull(String value) {
    return value == null || value.isBlank() ? null : value;
  }

  @Override
  public String toString() {
    return "AdminCredentials[username=%s, password=%s]"
        .formatted(username, password == null ? null : "(hidden)");
  }
}
