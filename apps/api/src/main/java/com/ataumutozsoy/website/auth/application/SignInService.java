package com.ataumutozsoy.website.auth.application;

import com.ataumutozsoy.website.auth.domain.AdminUser;
import com.ataumutozsoy.website.auth.domain.FailedAttempts;
import com.ataumutozsoy.website.auth.domain.FailedAttempts.Reservation;
import com.ataumutozsoy.website.auth.persistence.AdminUserRepository;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.HexFormat;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Checks the admin's credentials (spec 0007, R-2, R-3, R-9).
 *
 * <p>The attempt is reserved before anything else, so a blocked address is never hashed for. An
 * unknown username still runs a hash check, against a dummy hash made at startup by the same
 * encoder, so it carries the same parameters and costs the same time (plan check round 3, L-4).
 * Each outcome writes one log line with the time, the client address and the outcome; the password
 * never, the username only on a success (R-9).
 */
@Service
public class SignInService {

  private static final Logger LOG = LoggerFactory.getLogger(SignInService.class);

  private final AdminUserRepository admins;
  private final PasswordEncoder encoder;
  private final FailedAttempts attempts;
  private final Clock clock;
  private final String dummyHash;

  public SignInService(
      AdminUserRepository admins, PasswordEncoder encoder, FailedAttempts attempts, Clock clock) {
    this.admins = admins;
    this.encoder = encoder;
    this.attempts = attempts;
    this.clock = clock;
    byte[] random = new byte[24];
    new SecureRandom().nextBytes(random);
    this.dummyHash = encoder.encode(HexFormat.of().formatHex(random));
  }

  public SignInResult signIn(String username, String password, String clientAddress) {
    if (attempts.reserve(clientAddress) instanceof Reservation.Blocked blocked) {
      LOG.info("Sign-in blocked at={} address={}", clock.instant(), clientAddress);
      return new SignInResult.Blocked(blocked.retryAfter());
    }
    boolean settled = false;
    try {
      Optional<AdminUser> admin = admins.findByUsername(username);
      boolean matches =
          encoder.matches(password, admin.map(AdminUser::passwordHash).orElse(dummyHash))
              && admin.isPresent();
      if (matches) {
        attempts.clear(clientAddress);
        settled = true;
        String name = admin.get().username();
        LOG.info(
            "Sign-in success at={} address={} username={}", clock.instant(), clientAddress, name);
        return new SignInResult.SignedIn(name);
      }
      attempts.confirmFailure(clientAddress);
      settled = true;
      LOG.info("Sign-in failure at={} address={}", clock.instant(), clientAddress);
      return new SignInResult.Rejected();
    } finally {
      if (!settled) {
        attempts.release(clientAddress);
      }
    }
  }

  /** The hash an unknown username is checked against; for the parameter test (A-4). */
  String dummyHash() {
    return dummyHash;
  }
}
