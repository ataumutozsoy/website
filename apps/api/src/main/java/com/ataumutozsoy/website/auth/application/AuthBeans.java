package com.ataumutozsoy.website.auth.application;

import com.ataumutozsoy.website.auth.domain.FailedAttempts;
import java.time.Clock;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/** The password hash (docs/security.md: Argon2id) and the auth settings. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({AdminCredentials.class, AuthSettings.class})
public class AuthBeans {

  /**
   * Argon2id at OWASP's minimum: 19 MiB of memory, 2 iterations, 1 lane; 16-byte salt, 32-byte hash
   * (spec 0015, CB-3). A stored hash carries its own parameters, so hashes made with Spring's v5.8
   * defaults (16 MiB) still verify; they are replaced when the password is rotated.
   */
  @Bean
  PasswordEncoder passwordEncoder() {
    return new Argon2PasswordEncoder(16, 32, 1, 19456, 2);
  }

  @Bean
  FailedAttempts failedAttempts(AuthSettings settings, Clock clock) {
    return new FailedAttempts(
        settings.rateLimit().attempts(), settings.rateLimit().window(), clock);
  }
}
