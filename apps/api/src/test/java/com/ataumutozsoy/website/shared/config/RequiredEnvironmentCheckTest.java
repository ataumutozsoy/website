package com.ataumutozsoy.website.shared.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

/**
 * Spec 0001, AC-5: which required variables count as missing, independent of the OS environment
 * (review round 2, L-3). Startup itself is covered by {@link MissingSecretTest}.
 */
class RequiredEnvironmentCheckTest {

  @Test
  void anAbsentVariableIsMissing() {
    MockEnvironment environment =
        new MockEnvironment().withProperty("DB_NAME", "website").withProperty("DB_USER", "website");

    assertThat(RequiredEnvironmentCheck.missingFrom(environment)).containsExactly("DB_PASSWORD");
  }

  @Test
  void aBlankVariableIsMissing() {
    MockEnvironment environment =
        new MockEnvironment()
            .withProperty("DB_NAME", "website")
            .withProperty("DB_USER", " ")
            .withProperty("DB_PASSWORD", "");

    assertThat(RequiredEnvironmentCheck.missingFrom(environment))
        .containsExactly("DB_USER", "DB_PASSWORD");
  }

  @Test
  void nothingIsMissingWhenAllAreSet() {
    MockEnvironment environment =
        new MockEnvironment()
            .withProperty("DB_NAME", "website")
            .withProperty("DB_USER", "website")
            .withProperty("DB_PASSWORD", "change-me");

    assertThat(RequiredEnvironmentCheck.missingFrom(environment)).isEmpty();
  }
}
