package com.ataumutozsoy.website.auth.application;

import com.ataumutozsoy.website.auth.domain.AdminUser;
import com.ataumutozsoy.website.auth.persistence.AdminUserRepository;
import java.time.Clock;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionOperations;

/**
 * Creates or rotates the admin account from configuration on every start (spec 0007, R-1).
 *
 * <p>It runs once every singleton exists — after Flyway has migrated — and before the web server
 * starts, so a refusal stops the API before it serves a request, and sessions from before a
 * rotation never answer one (plan check round 1, L-1). Messages name a setting or a rule, never a
 * value.
 */
@Component
public class AdminBootstrap implements SmartInitializingSingleton {

  static final String USERNAME = "ADMIN_USERNAME";
  static final String PASSWORD = "ADMIN_PASSWORD";
  static final int MIN_PASSWORD = 16;
  static final int MAX_USERNAME = 64;
  static final int MAX_PASSWORD = 128;

  private static final Logger LOG = LoggerFactory.getLogger(AdminBootstrap.class);

  private final AdminCredentials credentials;
  private final AdminUserRepository admins;
  private final PasswordEncoder encoder;
  private final AdminSessions sessions;
  private final Clock clock;
  private final TransactionOperations transactions;

  public AdminBootstrap(
      AdminCredentials credentials,
      AdminUserRepository admins,
      PasswordEncoder encoder,
      AdminSessions sessions,
      Clock clock,
      TransactionOperations transactions) {
    this.credentials = credentials;
    this.admins = admins;
    this.encoder = encoder;
    this.sessions = sessions;
    this.clock = clock;
    this.transactions = transactions;
  }

  @Override
  public void afterSingletonsInstantiated() {
    String username = credentials.configuredUsername();
    String password = credentials.configuredPassword();
    Optional<AdminUser> stored = admins.findFirstByOrderByIdAsc();

    if (username == null && password == null) {
      if (stored.isPresent()) {
        return; // optional once an admin is stored (R-1)
      }
      throw refuse(
          "No admin account is stored and " + USERNAME + " and " + PASSWORD + " are not set");
    }
    if (username == null) {
      throw refuse(USERNAME + " is not set (" + PASSWORD + " is)");
    }
    if (password == null) {
      throw refuse(PASSWORD + " is not set (" + USERNAME + " is)");
    }
    if (password.length() < MIN_PASSWORD) {
      throw refuse(PASSWORD + " must be at least " + MIN_PASSWORD + " characters");
    }
    if (password.length() > MAX_PASSWORD) {
      throw refuse(PASSWORD + " must be at most " + MAX_PASSWORD + " characters");
    }
    if (username.length() > MAX_USERNAME) {
      throw refuse(USERNAME + " must be at most " + MAX_USERNAME + " characters");
    }

    if (stored.isEmpty()) {
      admins.save(new AdminUser(username, encoder.encode(password), clock.instant()));
      LOG.info("Admin account created from configuration");
      return;
    }
    AdminUser admin = stored.get();
    // Argon2id hashes are salted: a change is detected with matches(), never by comparing
    // hashes, or every start would end every session (plan check round 2, L-4).
    boolean changed =
        !admin.username().equals(username) || !encoder.matches(password, admin.passwordHash());
    if (changed) {
      String hash = encoder.encode(password);
      // One transaction: if ending the sessions failed after the new hash was stored, the next
      // start would see no change and the old sessions would live on.
      int ended =
          transactions.execute(status -> {
            admin.replaceCredentials(username, hash, clock.instant());
            admins.save(admin);
            return sessions.endAll();
          });
      LOG.info("Admin credentials changed from configuration; {} session(s) ended", ended);
    }
  }

  private static IllegalStateException refuse(String reason) {
    return new IllegalStateException("Admin account: " + reason + " — see .env.example");
  }
}
