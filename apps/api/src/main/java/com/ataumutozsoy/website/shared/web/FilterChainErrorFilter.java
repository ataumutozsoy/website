package com.ataumutozsoy.website.shared.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.TransactionException;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Answers an error that escapes the filter chain with Problem Details instead of the servlet
 * container's error page (spec 0007, AC-9; review round 4, M-1). The likeliest one is the session
 * store's lookup while the database is down: it fails again on the {@code /error} dispatch, so
 * Tomcat would write its own HTML page. Here the response is written at once, with no forward.
 *
 * <p>A database failure is a 503, anything else a 500; the client sees only a correlation id, the
 * log keeps the cause under it. It runs outside the session repository filter (see {@link
 * FilterChainErrors}).
 */
public final class FilterChainErrorFilter extends OncePerRequestFilter {

  private static final Logger LOG = LoggerFactory.getLogger(FilterChainErrorFilter.class);

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    try {
      chain.doFilter(request, response);
    } catch (RuntimeException | ServletException ex) {
      if (response.isCommitted()) {
        throw ex;
      }
      String correlationId = UUID.randomUUID().toString();
      boolean storeDown = causedByTheDatabase(ex);
      HttpStatus status =
          storeDown ? HttpStatus.SERVICE_UNAVAILABLE : HttpStatus.INTERNAL_SERVER_ERROR;
      LOG.error("Filter-chain error correlationId={} status={}", correlationId, status.value(), ex);
      response.reset();
      ErrorResponses.write(
          response,
          status,
          (storeDown ? "The service is temporarily unavailable." : "Something went wrong.")
              + " Reference: "
              + correlationId,
          correlationId);
    }
  }

  static boolean causedByTheDatabase(Throwable ex) {
    for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
      if (cause instanceof DataAccessException || cause instanceof TransactionException) {
        return true;
      }
      if (cause.getCause() == cause) {
        break;
      }
    }
    return false;
  }
}
