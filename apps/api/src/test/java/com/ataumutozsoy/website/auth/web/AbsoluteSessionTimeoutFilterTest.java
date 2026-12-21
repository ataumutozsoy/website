package com.ataumutozsoy.website.auth.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;

/** Spec 0007, AC-7 (R-4): a session ends 8 hours after sign-in. */
class AbsoluteSessionTimeoutFilterTest {

  static final Instant SIGNED_IN = Instant.parse("2026-12-21T08:00:00Z");
  static final Duration LIMIT = Duration.ofHours(8);

  static MockHttpSession run(Instant now, Object signedInAt) throws Exception {
    MockHttpSession session = new MockHttpSession();
    if (signedInAt != null) {
      session.setAttribute(AbsoluteSessionTimeoutFilter.SIGNED_IN_AT, signedInAt);
    }
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setSession(session);
    MockFilterChain chain = new MockFilterChain();

    new AbsoluteSessionTimeoutFilter(LIMIT, Clock.fixed(now, ZoneOffset.UTC))
        .doFilter(request, new MockHttpServletResponse(), chain);

    assertThat(chain.getRequest()).as("the chain always goes on").isNotNull();
    return session;
  }

  @Test
  void aSessionJustUnderTheLimitStays() throws Exception {
    MockHttpSession session = run(SIGNED_IN.plus(LIMIT).minusMillis(1), SIGNED_IN.toEpochMilli());

    assertThat(session.isInvalid()).isFalse();
  }

  @Test
  void aSessionAtTheLimitEnds() throws Exception {
    MockHttpSession session = run(SIGNED_IN.plus(LIMIT), SIGNED_IN.toEpochMilli());

    assertThat(session.isInvalid()).isTrue();
  }

  @Test
  void aSessionWithoutASignInTimeIsLeftAlone() throws Exception {
    assertThat(run(SIGNED_IN.plus(Duration.ofDays(2)), null).isInvalid()).isFalse();
  }

  @Test
  void noSessionIsFine() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest();
    MockFilterChain chain = new MockFilterChain();

    new AbsoluteSessionTimeoutFilter(LIMIT, Clock.systemUTC())
        .doFilter(request, new MockHttpServletResponse(), chain);

    assertThat(request.getSession(false)).isNull();
  }
}
