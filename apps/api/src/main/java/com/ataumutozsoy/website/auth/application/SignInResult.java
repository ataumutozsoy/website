package com.ataumutozsoy.website.auth.application;

import java.time.Duration;

/** The outcome of one sign-in (spec 0007, R-2, R-3). */
public sealed interface SignInResult {

  record SignedIn(String username) implements SignInResult {}

  /** Unknown username or wrong password: deliberately one outcome (R-2). */
  record Rejected() implements SignInResult {}

  /** Too many failures from this address; the credentials were not checked (R-3). */
  record Blocked(Duration retryAfter) implements SignInResult {}
}
