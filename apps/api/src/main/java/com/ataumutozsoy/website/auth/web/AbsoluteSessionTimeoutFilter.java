package com.ataumutozsoy.website.auth.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Ends a session a fixed time after sign-in, however busy it is (spec 0007, R-4: 8 hours). The idle
 * limit is Spring Session's own.
 *
 * <p>It sits inside the app's security chain, before the security context is loaded, so the request
 * it ends is answered as signed out. It is never a bean: Boot would register a filter bean a second
 * time, outside the chain (plan check round 2, L-3).
 */
public final class AbsoluteSessionTimeoutFilter extends OncePerRequestFilter {

  /** Epoch milliseconds of the sign-in; a {@code Long}, stored by the sign-in endpoint. */
  public static final String SIGNED_IN_AT = "signedInAt";

  private final Duration limit;
  private final Clock clock;

  public AbsoluteSessionTimeoutFilter(Duration limit, Clock clock) {
    this.limit = limit;
    this.clock = clock;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    HttpSession session = request.getSession(false);
    if (session != null
        && session.getAttribute(SIGNED_IN_AT) instanceof Long signedInAt
        && !clock.instant().isBefore(Instant.ofEpochMilli(signedInAt).plus(limit))) {
      session.invalidate();
    }
    chain.doFilter(request, response);
  }
}
