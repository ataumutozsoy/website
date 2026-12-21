package com.ataumutozsoy.website.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ataumutozsoy.website.auth.domain.AdminUser;
import com.ataumutozsoy.website.auth.persistence.AdminUserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionOperations;

/** Spec 0007, AC-1 and AC-2: every rule of the admin bootstrap (plan, step 2). */
class AdminBootstrapTest {

  static final String GOOD_PASSWORD = "bootstrap-unit-pw-81c3"; // gitleaks:allow (test marker)
  static final Instant NOW = Instant.parse("2026-12-21T10:00:00Z");

  AdminUserRepository admins;
  PasswordEncoder encoder;
  AdminSessions sessions;
  Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

  @BeforeEach
  void mocks() {
    admins = mock(AdminUserRepository.class);
    encoder = mock(PasswordEncoder.class);
    sessions = mock(AdminSessions.class);
    when(encoder.encode(any())).thenAnswer(i -> "hash(" + i.getArgument(0) + ")");
    when(encoder.matches(any(), any()))
        .thenAnswer(i -> ("hash(" + i.getArgument(0) + ")").equals(i.getArgument(1)));
    when(admins.findFirstByOrderByIdAsc()).thenReturn(Optional.empty());
  }

  AdminBootstrap bootstrap(String username, String password) {
    return new AdminBootstrap(
        new AdminCredentials(username, password),
        admins,
        encoder,
        sessions,
        clock,
        TransactionOperations.withoutTransaction());
  }

  void stored(String username, String password) {
    when(admins.findFirstByOrderByIdAsc())
        .thenReturn(
            Optional.of(new AdminUser(username, "hash(" + password + ")", NOW.minusSeconds(60))));
  }

  @Test
  void createsTheAdminFromConfigurationWithAHashNeverThePassword() {
    bootstrap("owner", GOOD_PASSWORD).afterSingletonsInstantiated();

    ArgumentCaptor<AdminUser> saved = ArgumentCaptor.forClass(AdminUser.class);
    verify(admins).save(saved.capture());
    assertThat(saved.getValue().username()).isEqualTo("owner");
    assertThat(saved.getValue().passwordHash()).isEqualTo("hash(" + GOOD_PASSWORD + ")");
    assertThat(saved.getValue().updatedAt()).isEqualTo(NOW);
    verify(sessions, never()).endAll();
  }

  @Test
  void bothUnsetWithAStoredAdminKeepsIt() {
    stored("owner", GOOD_PASSWORD);

    bootstrap(null, null).afterSingletonsInstantiated();

    verify(admins, never()).save(any());
    verify(sessions, never()).endAll();
  }

  @Test
  void blankSettingsCountAsUnset() {
    stored("owner", GOOD_PASSWORD);

    bootstrap("  ", "").afterSingletonsInstantiated();

    verify(admins, never()).save(any());
  }

  @Test
  void bothUnsetWithNoAdminStoredRefusesNamingBothSettings() {
    assertThatThrownBy(() -> bootstrap(null, " ").afterSingletonsInstantiated())
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("ADMIN_USERNAME")
        .hasMessageContaining("ADMIN_PASSWORD");
  }

  @Test
  void onlyThePasswordSetRefusesNamingTheUsernameSetting() {
    stored("owner", GOOD_PASSWORD);

    assertThatThrownBy(() -> bootstrap("", GOOD_PASSWORD).afterSingletonsInstantiated())
        .isInstanceOf(IllegalStateException.class)
        .hasMessageStartingWith("Admin account: ADMIN_USERNAME is not set")
        .hasMessageNotContaining(GOOD_PASSWORD);
    verify(admins, never()).save(any());
  }

  @Test
  void onlyTheUsernameSetRefusesNamingThePasswordSetting() {
    stored("owner", GOOD_PASSWORD);

    assertThatThrownBy(() -> bootstrap("owner", null).afterSingletonsInstantiated())
        .isInstanceOf(IllegalStateException.class)
        .hasMessageStartingWith("Admin account: ADMIN_PASSWORD is not set")
        .hasMessageNotContaining("owner");
  }

  @Test
  void aPasswordUnderSixteenCharactersIsRefusedNamingTheRule() {
    String fifteen = "a".repeat(15);

    assertThatThrownBy(() -> bootstrap("owner", fifteen).afterSingletonsInstantiated())
        .hasMessageContaining("ADMIN_PASSWORD must be at least 16 characters")
        .hasMessageNotContaining(fifteen);
    verify(admins, never()).save(any());
  }

  @Test
  void aPasswordOfExactlySixteenCharactersIsAccepted() {
    bootstrap("owner", "b".repeat(16)).afterSingletonsInstantiated();

    verify(admins).save(any());
  }

  @Test
  void aPasswordOver128CharactersIsRefusedNamingTheRule() {
    String long129 = "c".repeat(129);

    assertThatThrownBy(() -> bootstrap("owner", long129).afterSingletonsInstantiated())
        .hasMessageContaining("ADMIN_PASSWORD must be at most 128 characters")
        .hasMessageNotContaining(long129);
  }

  @Test
  void aUsernameOver64CharactersIsRefusedNamingTheRule() {
    String long65 = "u".repeat(65);

    assertThatThrownBy(() -> bootstrap(long65, GOOD_PASSWORD).afterSingletonsInstantiated())
        .hasMessageContaining("ADMIN_USERNAME must be at most 64 characters")
        .hasMessageNotContaining(long65);
  }

  @Test
  void unchangedCredentialsKeepEverySession() {
    stored("owner", GOOD_PASSWORD);

    bootstrap("owner", GOOD_PASSWORD).afterSingletonsInstantiated();

    verify(admins, never()).save(any());
    verify(sessions, never()).endAll();
  }

  @Test
  void aNewPasswordReplacesTheHashAndEndsEverySession() {
    stored("owner", GOOD_PASSWORD);
    String rotated = GOOD_PASSWORD + "-rotated";

    bootstrap("owner", rotated).afterSingletonsInstantiated();

    ArgumentCaptor<AdminUser> saved = ArgumentCaptor.forClass(AdminUser.class);
    verify(admins).save(saved.capture());
    assertThat(saved.getValue().passwordHash()).isEqualTo("hash(" + rotated + ")");
    assertThat(saved.getValue().updatedAt()).isEqualTo(NOW);
    verify(sessions).endAll();
  }

  @Test
  void aNewUsernameReplacesItAndEndsEverySession() {
    stored("owner", GOOD_PASSWORD);

    bootstrap("new-owner", GOOD_PASSWORD).afterSingletonsInstantiated();

    ArgumentCaptor<AdminUser> saved = ArgumentCaptor.forClass(AdminUser.class);
    verify(admins).save(saved.capture());
    assertThat(saved.getValue().username()).isEqualTo("new-owner");
    verify(sessions).endAll();
  }

  @Test
  void theCredentialsNeverShowThePasswordWhenPrinted() {
    assertThat(new AdminCredentials("owner", GOOD_PASSWORD).toString())
        .doesNotContain(GOOD_PASSWORD);
  }
}
