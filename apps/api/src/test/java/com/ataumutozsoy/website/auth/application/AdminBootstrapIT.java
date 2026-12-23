package com.ataumutozsoy.website.auth.application;

import static com.ataumutozsoy.website.support.PostgresDatabase.ADMIN_SENTINEL_PASSWORD;
import static com.ataumutozsoy.website.support.PostgresDatabase.SENTINEL_PASSWORD;
import static com.ataumutozsoy.website.support.PostgresDatabase.admin;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ataumutozsoy.website.WebsiteApplication;
import com.ataumutozsoy.website.support.AdminHttp;
import com.ataumutozsoy.website.support.PostgresDatabase;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Spec 0007, AC-1 and AC-2 on a real database. Every case starts the app on a database of its own
 * (plan check round 1, L-5), so no case depends on another or on the order they run in.
 */
@ExtendWith(OutputCaptureExtension.class)
class AdminBootstrapIT {

  static final String ROTATED_PASSWORD = "admin-rotated-pw-0e7c94aa"; // gitleaks:allow (marker)

  @BeforeAll
  static void database() {
    PostgresDatabase.ensureStarted();
  }

  static String freshDatabase() {
    String name = "bootstrap_" + UUID.randomUUID().toString().replace("-", "");
    admin("CREATE DATABASE " + name);
    return name;
  }

  static ConfigurableApplicationContext start(String database, String username, String password) {
    return new SpringApplication(WebsiteApplication.class)
        .run(
            "--DB_NAME=" + database,
            "--ADMIN_USERNAME=" + username,
            "--ADMIN_PASSWORD=" + password,
            "--server.port=0",
            "--management.server.port=0");
  }

  static Map<String, Object> storedAdmin(ConfigurableApplicationContext app) {
    return app.getBean(JdbcTemplate.class)
        .queryForMap("SELECT username, password_hash FROM admin_users");
  }

  static void seedSession(ConfigurableApplicationContext app) {
    app.getBean(JdbcTemplate.class)
        .update(
            "INSERT INTO spring_session (primary_id, session_id, creation_time, last_access_time,"
                + " max_inactive_interval, expiry_time, principal_name)"
                + " VALUES (?, ?, 0, 0, 1800, 9999999999999, 'owner')",
            UUID.randomUUID().toString(),
            UUID.randomUUID().toString());
  }

  static int sessionRows(ConfigurableApplicationContext app) {
    return app.getBean(JdbcTemplate.class)
        .queryForObject("SELECT count(*) FROM spring_session", Integer.class);
  }

  @Test
  void theFirstStartCreatesTheAdminWithAnArgon2idHash(CapturedOutput output) {
    String db = freshDatabase();
    try (ConfigurableApplicationContext app = start(db, "owner", ADMIN_SENTINEL_PASSWORD)) {
      Map<String, Object> row = storedAdmin(app);
      assertThat(row.get("username")).isEqualTo("owner");
      assertThat(row).doesNotContainValue(ADMIN_SENTINEL_PASSWORD);
      String hash = (String) row.get("password_hash");
      assertThat(hash).startsWith("$argon2id$").doesNotContain(ADMIN_SENTINEL_PASSWORD);
      assertThat(app.getBean(PasswordEncoder.class).matches(ADMIN_SENTINEL_PASSWORD, hash))
          .isTrue();
    }
    assertThat(output.getAll())
        .contains("Admin account created from configuration")
        .doesNotContain("generated security password") // plan check round 2, L-7
        .doesNotContain(ADMIN_SENTINEL_PASSWORD)
        .doesNotContain(SENTINEL_PASSWORD);
  }

  @Test
  void anUnchangedRestartKeepsTheHashAndEverySession() {
    String db = freshDatabase();
    String hash;
    try (ConfigurableApplicationContext app = start(db, "owner", ADMIN_SENTINEL_PASSWORD)) {
      hash = (String) storedAdmin(app).get("password_hash");
      seedSession(app);
    }
    try (ConfigurableApplicationContext app = start(db, "owner", ADMIN_SENTINEL_PASSWORD)) {
      assertThat(storedAdmin(app).get("password_hash")).isEqualTo(hash);
      assertThat(sessionRows(app)).isEqualTo(1);
    }
  }

  @Test
  void aNewPasswordReplacesTheHashAndEndsEverySession(CapturedOutput output) {
    String db = freshDatabase();
    try (ConfigurableApplicationContext app = start(db, "owner", ADMIN_SENTINEL_PASSWORD)) {
      seedSession(app);
      seedSession(app);
    }
    try (ConfigurableApplicationContext app = start(db, "owner", ROTATED_PASSWORD)) {
      String hash = (String) storedAdmin(app).get("password_hash");
      PasswordEncoder encoder = app.getBean(PasswordEncoder.class);
      assertThat(encoder.matches(ROTATED_PASSWORD, hash)).isTrue();
      assertThat(encoder.matches(ADMIN_SENTINEL_PASSWORD, hash)).isFalse();
      assertThat(sessionRows(app)).isZero();
    }
    assertThat(output.getAll())
        .contains("Admin credentials changed from configuration; 2 session(s) ended")
        .doesNotContain(ADMIN_SENTINEL_PASSWORD)
        .doesNotContain(ROTATED_PASSWORD);
  }

  @Test
  void aNewUsernameReplacesItAndEndsEverySession() {
    String db = freshDatabase();
    try (ConfigurableApplicationContext app = start(db, "owner", ADMIN_SENTINEL_PASSWORD)) {
      seedSession(app);
    }
    try (ConfigurableApplicationContext app = start(db, "new-owner", ADMIN_SENTINEL_PASSWORD)) {
      assertThat(storedAdmin(app).get("username")).isEqualTo("new-owner");
      assertThat(
              app.getBean(JdbcTemplate.class)
                  .queryForObject("SELECT count(*) FROM admin_users", Integer.class))
          .isEqualTo(1);
      assertThat(sessionRows(app)).isZero();
    }
  }

  static String base(ConfigurableApplicationContext app) {
    return "http://localhost:" + ((WebServerApplicationContext) app).getWebServer().getPort();
  }

  @Test
  void aNewHashUsesOwaspsMinimumParameters() {
    // Spec 0015, CB-3.
    try (ConfigurableApplicationContext app =
        start(freshDatabase(), "owner", ADMIN_SENTINEL_PASSWORD)) {
      assertThat((String) storedAdmin(app).get("password_hash"))
          .startsWith("$argon2id$v=19$m=19456,t=2,p=1$");
    }
  }

  @Test
  void aHashWithTheOldParametersIsKeptAndStillSignsIn() throws Exception {
    // Spec 0015, PB-1: a hash stored before CB-3 (Spring's v5.8 defaults) is not re-hashed.
    String db = freshDatabase();
    String old =
        Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8().encode(ADMIN_SENTINEL_PASSWORD);
    assertThat(old).startsWith("$argon2id$v=19$m=16384,t=2,p=1$");
    try (ConfigurableApplicationContext app = start(db, "owner", ADMIN_SENTINEL_PASSWORD)) {
      app.getBean(JdbcTemplate.class).update("UPDATE admin_users SET password_hash = ?", old);
    }
    try (ConfigurableApplicationContext app = start(db, "owner", ADMIN_SENTINEL_PASSWORD)) {
      assertThat(storedAdmin(app).get("password_hash")).isEqualTo(old);
      HttpResponse<String> signedIn =
          AdminHttp.signInResponse(base(app), "owner", ADMIN_SENTINEL_PASSWORD);
      assertThat(signedIn.statusCode()).isEqualTo(200);
      assertThat(storedAdmin(app).get("password_hash")).isEqualTo(old);
    }
  }

  @Test
  void afterAUsernameRotationOnlyTheNewUsernameSignsIn() throws Exception {
    // Spec 0015, PB-2 (B-18): proven by a sign-in, not only by the stored row.
    String db = freshDatabase();
    try (ConfigurableApplicationContext app = start(db, "owner", ADMIN_SENTINEL_PASSWORD)) {
      assertThat(AdminHttp.signInResponse(base(app), "owner", ADMIN_SENTINEL_PASSWORD).statusCode())
          .isEqualTo(200);
    }
    try (ConfigurableApplicationContext app = start(db, "new-owner", ADMIN_SENTINEL_PASSWORD)) {
      HttpResponse<String> unknown =
          AdminHttp.signInResponse(base(app), "nobody-else", ADMIN_SENTINEL_PASSWORD);
      HttpResponse<String> old =
          AdminHttp.signInResponse(base(app), "owner", ADMIN_SENTINEL_PASSWORD);
      assertThat(old.statusCode()).isEqualTo(401);
      assertThat(old.body()).isEqualTo(unknown.body());

      HttpResponse<String> renamed =
          AdminHttp.signInResponse(base(app), "new-owner", ADMIN_SENTINEL_PASSWORD);
      assertThat(renamed.statusCode()).isEqualTo(200);
    }
  }

  @Test
  void noStoredAdminAndNoSettingsStopsStartupBeforeTheServerStarts(CapturedOutput output) {
    String db = freshDatabase();

    assertThatThrownBy(() -> start(db, "", "").close())
        .hasStackTraceContaining("ADMIN_USERNAME and ADMIN_PASSWORD are not set");
    assertThat(output.getAll()).doesNotContain("Tomcat started");
  }

  @Test
  void aShortPasswordStopsStartupNamingTheRuleNeverTheValue(CapturedOutput output) {
    String db = freshDatabase();
    String shortPassword = "short-pw-4e1a"; // 13 characters; gitleaks:allow (test marker)

    assertThatThrownBy(() -> start(db, "owner", shortPassword).close())
        .hasStackTraceContaining("ADMIN_PASSWORD must be at least 16 characters");
    assertThat(output.getAll()).doesNotContain(shortPassword).doesNotContain("Tomcat started");
  }

  @Test
  void onlyOneSettingStopsStartupNamingTheMissingOne(CapturedOutput output) {
    String db = freshDatabase();

    assertThatThrownBy(() -> start(db, "owner", "").close())
        .hasStackTraceContaining("ADMIN_PASSWORD is not set");
    assertThat(output.getAll()).doesNotContain("Tomcat started");
  }
}
