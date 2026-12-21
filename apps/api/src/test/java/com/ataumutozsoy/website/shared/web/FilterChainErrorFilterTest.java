package com.ataumutozsoy.website.shared.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.transaction.CannotCreateTransactionException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Spec 0007, AC-9 (review round 4, M-1): an error that escapes the filter chain is Problem Details
 * with only a correlation id and the admin API's headers. {@code FilterChainErrorProblemIT} proves
 * it on the real server, where Tomcat's error page is what it replaces.
 */
@ExtendWith(OutputCaptureExtension.class)
class FilterChainErrorFilterTest {

  private static final String INTERNAL_DETAIL = "internal-detail-8b1f Connection refused";

  private final FilterChainErrorFilter filter = new FilterChainErrorFilter();

  private static MockHttpServletResponse run(FilterChain chain) throws Exception {
    MockHttpServletResponse response = new MockHttpServletResponse();
    new FilterChainErrorFilter()
        .doFilter(new MockHttpServletRequest("GET", "/api/admin/session"), response, chain);
    return response;
  }

  private static JsonNode problemWithoutInternals(MockHttpServletResponse response)
      throws Exception {
    assertThat(response.getContentType()).startsWith("application/problem+json");
    assertThat(response.getHeader("X-Robots-Tag")).isEqualTo("noindex");
    assertThat(response.getHeader("X-Content-Type-Options")).isEqualTo("nosniff");
    assertThat(response.getHeader("Cache-Control")).isEqualTo("no-store");
    String body = response.getContentAsString();
    assertThat(body)
        .doesNotContain("internal-detail-8b1f")
        .doesNotContain("Connection refused")
        .doesNotContain("Exception")
        .doesNotContain("at org.");
    JsonNode problem = new JsonMapper().readTree(body);
    String correlationId = problem.get("correlationId").asString();
    assertThat(correlationId).matches("[0-9a-f-]{36}");
    assertThat(problem.get("detail").asString()).endsWith("Reference: " + correlationId);
    return problem;
  }

  @Test
  void aDatabaseFailureInTheChainIsA503ProblemWithOnlyACorrelationId(CapturedOutput output)
      throws Exception {
    MockHttpServletResponse response =
        run((request, res) -> {
          throw new CannotCreateTransactionException(
              "Could not open JDBC Connection", new IllegalStateException(INTERNAL_DETAIL));
        });

    assertThat(response.getStatus()).isEqualTo(503);
    JsonNode problem = problemWithoutInternals(response);
    assertThat(problem.get("status").asInt()).isEqualTo(503);
    assertThat(output.getAll())
        .contains("correlationId=" + problem.get("correlationId").asString());
  }

  @Test
  void anyOtherErrorInTheChainIsA500ProblemWithOnlyACorrelationId() throws Exception {
    MockHttpServletResponse response =
        run((request, res) -> {
          throw new IllegalStateException(INTERNAL_DETAIL);
        });

    assertThat(response.getStatus()).isEqualTo(500);
    assertThat(problemWithoutInternals(response).get("status").asInt()).isEqualTo(500);
  }

  @Test
  void aResponseAlreadySentIsLeftAsItIs() {
    MockHttpServletResponse response = new MockHttpServletResponse();
    assertThatThrownBy(() ->
            filter.doFilter(
                new MockHttpServletRequest("GET", "/api/admin/session"),
                response,
                (request, res) -> {
                  res.getWriter().write("partial");
                  res.flushBuffer();
                  throw new IllegalStateException(INTERNAL_DETAIL);
                }))
        .isInstanceOf(IllegalStateException.class);
    assertThat(response.getContentType()).isNull();
  }

  @Test
  void aRequestWithoutAnErrorPassesUntouched() throws Exception {
    MockHttpServletResponse response = run((request, res) -> res.getWriter().write("ok"));

    assertThat(response.getStatus()).isEqualTo(200);
    assertThat(response.getContentAsString()).isEqualTo("ok");
    assertThat(response.getHeader("X-Robots-Tag")).isNull();
  }
}
