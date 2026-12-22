package com.ataumutozsoy.website.shared.web;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

/**
 * Problem Details written straight to the response, for errors that happen before or outside the
 * security chain's header writers and the controller advice (spec 0007, AC-9; review round 4, M-1).
 * The detail is fixed text, never an exception message; the headers are the ones the admin API
 * always sends.
 */
final class ErrorResponses {

  private ErrorResponses() {}

  /** Writes the problem; {@code correlationId} may be null when there is nothing to look up. */
  static void write(
      HttpServletResponse response, HttpStatus status, String detail, String correlationId)
      throws IOException {
    response.setStatus(status.value());
    response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
    response.setHeader("X-Robots-Tag", "noindex");
    response.setHeader("X-Content-Type-Options", "nosniff");
    response.setHeader("Cache-Control", "no-store");
    String reference = correlationId == null ? "" : ",\"correlationId\":\"" + correlationId + "\"";
    response
        .getWriter()
        .write(
            "{\"type\":\"about:blank\",\"title\":\"%s\",\"status\":%d,\"detail\":\"%s\"%s}"
                .formatted(status.getReasonPhrase(), status.value(), detail, reference));
  }
}
