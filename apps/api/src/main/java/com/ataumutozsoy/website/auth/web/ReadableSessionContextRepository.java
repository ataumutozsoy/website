package com.ataumutozsoy.website.auth.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.convert.ConversionException;
import org.springframework.core.serializer.support.SerializationFailedException;
import org.springframework.security.core.context.DeferredSecurityContext;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpRequestResponseHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;

/**
 * A stored session whose sign-in data can no longer be read counts as no session (spec 0015, CB-1):
 * for example one written before a Spring Security upgrade changed the serialized classes.
 *
 * <p>Spring Session reads attributes lazily, and its commit reads the security context to index the
 * principal name, outside any repository. Every request that touches the session marks it changed,
 * so a lazy guard alone would miss routes that never read the context. The context is therefore
 * probed as soon as it is loaded, which {@code SecurityContextHolderFilter} does on every app-chain
 * request (plan check round 1, M-1). An unreadable session is invalidated (its row deleted), one
 * line is logged without the session id, the bytes or the exception, and the request goes on
 * without authentication: the usual 401, which the web shows as "Your session has ended".
 */
public final class ReadableSessionContextRepository implements SecurityContextRepository {

  private static final Logger LOG = LoggerFactory.getLogger(ReadableSessionContextRepository.class);

  private final HttpSessionSecurityContextRepository delegate;
  private final Clock clock;

  public ReadableSessionContextRepository(
      HttpSessionSecurityContextRepository delegate, Clock clock) {
    this.delegate = delegate;
    this.clock = clock;
  }

  @Override
  public DeferredSecurityContext loadDeferredContext(HttpServletRequest request) {
    HttpSession session = request.getSession(false);
    if (session != null) {
      try {
        session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
      } catch (ConversionException | SerializationFailedException unreadable) {
        remove(request);
        return new Empty();
      }
    }
    return new Guarded(request, delegate.loadDeferredContext(request));
  }

  /**
   * @deprecated as in {@link SecurityContextRepository#loadContext}; kept guarded for callers that
   *     still use it.
   */
  @Override
  @Deprecated
  @SuppressWarnings("deprecation")
  public SecurityContext loadContext(HttpRequestResponseHolder holder) {
    try {
      return delegate.loadContext(holder);
    } catch (ConversionException | SerializationFailedException unreadable) {
      remove(holder.getRequest());
      return SecurityContextHolder.createEmptyContext();
    }
  }

  @Override
  public void saveContext(
      SecurityContext context, HttpServletRequest request, HttpServletResponse response) {
    delegate.saveContext(context, request, response);
  }

  @Override
  public boolean containsContext(HttpServletRequest request) {
    try {
      return delegate.containsContext(request);
    } catch (ConversionException | SerializationFailedException unreadable) {
      remove(request);
      return false;
    }
  }

  private void remove(HttpServletRequest request) {
    HttpSession session = request.getSession(false);
    if (session != null) {
      session.invalidate();
    }
    LOG.info(
        "Unreadable stored session removed at={} address={}",
        clock.instant(),
        ClientAddress.of(request).orElse("none"));
  }

  /** No authentication: the context an unreadable session leaves. */
  private static final class Empty implements DeferredSecurityContext {

    private final SecurityContext context = SecurityContextHolder.createEmptyContext();

    @Override
    public SecurityContext get() {
      return context;
    }

    @Override
    public boolean isGenerated() {
      return true;
    }
  }

  /**
   * The delegate's deferred context, loaded once through the same guard by both {@link #get} and
   * {@link #isGenerated} (plan check round 1, L-3).
   */
  private final class Guarded implements DeferredSecurityContext {

    private final HttpServletRequest request;
    private final DeferredSecurityContext loaded;
    private DeferredSecurityContext result;

    Guarded(HttpServletRequest request, DeferredSecurityContext loaded) {
      this.request = request;
      this.loaded = loaded;
    }

    private DeferredSecurityContext load() {
      if (result == null) {
        try {
          loaded.isGenerated();
          result = loaded;
        } catch (ConversionException | SerializationFailedException unreadable) {
          remove(request);
          result = new Empty();
        }
      }
      return result;
    }

    @Override
    public SecurityContext get() {
      return load().get();
    }

    @Override
    public boolean isGenerated() {
      return load().isGenerated();
    }
  }
}
