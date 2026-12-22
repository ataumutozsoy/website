package com.ataumutozsoy.website.auth.web;

import java.time.Duration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/**
 * The sign-in refusals, as Problem Details with fixed text (docs/conventions.md, Error handling;
 * plan check round 2, L-9). The shared advice writes them.
 */
final class SignInProblems {

  private SignInProblems() {}

  /** Unknown username or wrong password: one answer for both (R-2). */
  static final class Rejected extends ErrorResponseException {
    Rejected() {
      super(
          HttpStatus.UNAUTHORIZED,
          ProblemDetail.forStatusAndDetail(
              HttpStatus.UNAUTHORIZED, "Username or password is incorrect."),
          null);
    }
  }

  /** The address is blocked (R-3); {@code Retry-After} carries the seconds left. */
  static final class TooManyAttempts extends ErrorResponseException {
    TooManyAttempts(Duration retryAfter) {
      super(HttpStatus.TOO_MANY_REQUESTS, detail(minutes(retryAfter)), null);
      getHeaders().set(HttpHeaders.RETRY_AFTER, String.valueOf(seconds(retryAfter)));
    }

    private static ProblemDetail detail(long minutes) {
      return ProblemDetail.forStatusAndDetail(
          HttpStatus.TOO_MANY_REQUESTS,
          "Too many attempts. Try again in %d %s."
              .formatted(minutes, minutes == 1 ? "minute" : "minutes"));
    }
  }

  /** No usable client address: the request did not come through the web (plan round 2, M-1). */
  static final class NoClientAddress extends ErrorResponseException {
    NoClientAddress() {
      super(
          HttpStatus.BAD_REQUEST,
          ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "The request was refused."),
          null);
    }
  }

  static long seconds(Duration retryAfter) {
    long seconds = retryAfter.toSeconds() + (retryAfter.toNanosPart() > 0 ? 1 : 0);
    return Math.max(1, seconds);
  }

  static long minutes(Duration retryAfter) {
    return Math.max(1, (seconds(retryAfter) + 59) / 60);
  }
}
