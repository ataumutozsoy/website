package com.ataumutozsoy.website.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ataumutozsoy.website.auth.domain.AdminUser;
import com.ataumutozsoy.website.auth.domain.FailedAttempts;
import com.ataumutozsoy.website.auth.persistence.AdminUserRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Spec 0007, AC-4, AC-5 (R-2, R-3). */
class SignInServiceTest {

  static final String PASSWORD = "sign-in-unit-pw-3a9d71"; // gitleaks:allow (test marker)
  static final String ADDRESS = "192.0.2.10";
  static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-21T10:00:00Z"), ZoneOffset.UTC);

  PasswordEncoder encoder;
  AdminUserRepository admins;
  FailedAttempts attempts;
  SignInService service;

  @BeforeEach
  void setUp() {
    encoder = spy(Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8());
    admins = mock(AdminUserRepository.class);
    attempts = new FailedAttempts(5, Duration.ofMinutes(15), CLOCK);
    String hash = Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8().encode(PASSWORD);
    when(admins.findByUsername(anyString())).thenReturn(Optional.empty());
    when(admins.findByUsername("owner"))
        .thenReturn(Optional.of(new AdminUser("owner", hash, CLOCK.instant())));
    service = new SignInService(admins, encoder, attempts, CLOCK);
  }

  @Test
  void correctCredentialsSignIn() {
    assertThat(service.signIn("owner", PASSWORD, ADDRESS))
        .isEqualTo(new SignInResult.SignedIn("owner"));
  }

  @Test
  void aWrongPasswordAndAnUnknownUsernameGetTheSameOutcome() {
    assertThat(service.signIn("owner", "wrong-password-xyz", ADDRESS))
        .isEqualTo(new SignInResult.Rejected());
    assertThat(service.signIn("nobody", PASSWORD, ADDRESS)).isEqualTo(new SignInResult.Rejected());
  }

  @Test
  void anUnknownUsernameStillRunsAHashCheckAgainstTheDummyHash() {
    service.signIn("nobody", PASSWORD, ADDRESS);

    verify(encoder).matches(eq(PASSWORD), eq(service.dummyHash()));
  }

  @Test
  void theDummyHashCarriesTheEncodersParameters() {
    String real = Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8().encode("x");
    // $argon2id$v=19$m=16384,t=2,p=1$salt$hash: everything before the salt must match (A-4).
    assertThat(parameters(service.dummyHash())).isEqualTo(parameters(real));
    assertThat(service.dummyHash()).startsWith("$argon2id$");
  }

  @Test
  void theSixthFailureIsBlockedWithoutACredentialCheck() {
    for (int i = 0; i < 5; i++) {
      service.signIn("owner", "wrong-password-xyz", ADDRESS);
    }
    org.mockito.Mockito.clearInvocations(encoder, admins);

    SignInResult result = service.signIn("owner", PASSWORD, ADDRESS);

    assertThat(result).isInstanceOf(SignInResult.Blocked.class);
    verify(encoder, never()).matches(any(), any());
    verify(admins, never()).findByUsername(any());
  }

  @Test
  void aSuccessClearsTheCount() {
    for (int i = 0; i < 4; i++) {
      service.signIn("owner", "wrong-password-xyz", ADDRESS);
    }
    service.signIn("owner", PASSWORD, ADDRESS);
    for (int i = 0; i < 5; i++) {
      assertThat(service.signIn("owner", "wrong-password-xyz", ADDRESS))
          .isEqualTo(new SignInResult.Rejected());
    }
  }

  @Test
  void aReservedSlotIsReleasedAfterAnUnexpectedError() {
    when(admins.findByUsername("broken")).thenThrow(new IllegalStateException("database down"));
    for (int i = 0; i < 6; i++) {
      assertThatThrownBy(() -> service.signIn("broken", PASSWORD, ADDRESS))
          .isInstanceOf(IllegalStateException.class);
    }

    assertThat(service.signIn("owner", PASSWORD, ADDRESS))
        .isEqualTo(new SignInResult.SignedIn("owner"));
  }

  @Test
  void theAppsEncoderHashesAtOwaspsMinimumAndTheDummyHashFollowsIt() {
    // Spec 0015, CB-3: Argon2id, 19 MiB, 2 iterations, 1 lane.
    PasswordEncoder appEncoder = new AuthBeans().passwordEncoder();
    SignInService withAppEncoder = new SignInService(admins, appEncoder, attempts, CLOCK);

    assertThat(parameters(appEncoder.encode("x"))).isEqualTo("$argon2id$v=19$m=19456,t=2,p=1");
    assertThat(parameters(withAppEncoder.dummyHash())).isEqualTo("$argon2id$v=19$m=19456,t=2,p=1");
  }

  private static String parameters(String hash) {
    return hash.substring(0, hash.lastIndexOf('$', hash.lastIndexOf('$') - 1));
  }
}
