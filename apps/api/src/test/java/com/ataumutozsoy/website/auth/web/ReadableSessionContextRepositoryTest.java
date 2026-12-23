package com.ataumutozsoy.website.auth.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.core.convert.ConversionFailedException;
import org.springframework.core.convert.TypeDescriptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.DeferredSecurityContext;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

/**
 * Spec 0015, CB-1 and PB-5: an unreadable stored context counts as none; a readable one is kept.
 */
class ReadableSessionContextRepositoryTest {

  static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-23T10:00:00Z"), ZoneOffset.UTC);
  static final String KEY = HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY;

  final ReadableSessionContextRepository repository =
      new ReadableSessionContextRepository(new HttpSessionSecurityContextRepository(), CLOCK);

  /** A stored session whose security context fails to deserialize, as Spring Session reports it. */
  static final class UnreadableSession extends MockHttpSession {
    @Override
    public Object getAttribute(String name) {
      if (KEY.equals(name)) {
        throw new ConversionFailedException(
            TypeDescriptor.valueOf(byte[].class),
            TypeDescriptor.valueOf(Object.class),
            null,
            new IllegalStateException("class not found"));
      }
      return super.getAttribute(name);
    }
  }

  static MockHttpServletRequest requestWith(MockHttpSession session) {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/auth/session");
    request.setSession(session);
    return request;
  }

  @Test
  void anUnreadableContextIsRemovedBeforeAnythingReadsIt() {
    UnreadableSession session = new UnreadableSession();
    MockHttpServletRequest request = requestWith(session);

    DeferredSecurityContext context = repository.loadDeferredContext(request);

    assertThat(session.isInvalid()).isTrue();
    assertThat(context.isGenerated()).isTrue();
    assertThat(context.get().getAuthentication()).isNull();
  }

  @Test
  void containsContextAnswersFalseForAnUnreadableContext() {
    UnreadableSession session = new UnreadableSession();

    assertThat(repository.containsContext(requestWith(session))).isFalse();
    assertThat(session.isInvalid()).isTrue();
  }

  @Test
  void aReadableContextPassesThroughUnchanged() {
    MockHttpSession session = new MockHttpSession();
    SecurityContext stored =
        new SecurityContextImpl(
            UsernamePasswordAuthenticationToken.authenticated(
                "owner", null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
    session.setAttribute(KEY, stored);
    MockHttpServletRequest request = requestWith(session);

    DeferredSecurityContext context = repository.loadDeferredContext(request);

    assertThat(session.isInvalid()).isFalse();
    assertThat(context.isGenerated()).isFalse();
    assertThat(context.get().getAuthentication().getName()).isEqualTo("owner");
    assertThat(repository.containsContext(request)).isTrue();
  }

  @Test
  void noSessionIsAnEmptyGeneratedContextAndSavingStillWorks() {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/auth/session");
    DeferredSecurityContext context = repository.loadDeferredContext(request);
    assertThat(context.isGenerated()).isTrue();

    SecurityContext signedIn =
        new SecurityContextImpl(
            UsernamePasswordAuthenticationToken.authenticated(
                "owner", null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
    repository.saveContext(signedIn, request, new MockHttpServletResponse());

    assertThat(request.getSession(false).getAttribute(KEY)).isEqualTo(signedIn);
  }
}
