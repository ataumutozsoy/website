package com.ataumutozsoy.website.auth.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Component;

/**
 * The 401 and 403 that Spring Security raises in its filter chain, written as Problem Details
 * (docs/conventions.md; spec 0007, AC-9; plan check round 1, M-4). These never reach a controller
 * advice. The bodies are fixed text: no exception message, stack trace or internals.
 */
@Component
public class ProblemResponses {

  /** The 401 entry point: no valid session. */
  public void unauthorized(
      HttpServletRequest request, HttpServletResponse response, AuthenticationException cause)
      throws IOException {
    write(response, HttpStatus.UNAUTHORIZED, "Sign in to continue.");
  }

  /** The 403 handler: a state-changing request without a valid CSRF token, or access denied. */
  public void forbidden(
      HttpServletRequest request, HttpServletResponse response, AccessDeniedException cause)
      throws IOException {
    write(response, HttpStatus.FORBIDDEN, "The request was refused.");
  }

  private static void write(HttpServletResponse response, HttpStatus status, String detail)
      throws IOException {
    response.setStatus(status.value());
    response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
    response
        .getWriter()
        .write(
            "{\"type\":\"about:blank\",\"title\":\"%s\",\"status\":%d,\"detail\":\"%s\"}"
                .formatted(status.getReasonPhrase(), status.value(), detail));
  }
}
