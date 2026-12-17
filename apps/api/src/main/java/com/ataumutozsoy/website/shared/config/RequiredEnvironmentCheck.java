package com.ataumutozsoy.website.shared.config;

import java.util.List;
import org.springframework.boot.context.event.ApplicationEnvironmentPreparedEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.core.env.Environment;

/**
 * Stops startup when a required secret is missing (spec 0001, Requirement 5 / AC-5; plan A-2).
 *
 * <p>Spring Boot leaves an unresolvable {@code ${DB_PASSWORD}} placeholder as literal text, so
 * without this check a missing password would turn into a connection attempt with the wrong
 * credentials. The message names the variables only — never a value.
 */
public class RequiredEnvironmentCheck
    implements ApplicationListener<ApplicationEnvironmentPreparedEvent> {

  static final List<String> REQUIRED = List.of("DB_NAME", "DB_USER", "DB_PASSWORD");

  @Override
  public void onApplicationEvent(ApplicationEnvironmentPreparedEvent event) {
    List<String> missing = missingFrom(event.getEnvironment());
    if (!missing.isEmpty()) {
      throw new IllegalStateException(
          "Missing required environment variable(s): "
              + String.join(", ", missing)
              + " — see .env.example");
    }
  }

  static List<String> missingFrom(Environment environment) {
    return REQUIRED.stream()
        .filter(name -> {
          String value = environment.getProperty(name);
          return value == null || value.isBlank();
        })
        .toList();
  }
}
