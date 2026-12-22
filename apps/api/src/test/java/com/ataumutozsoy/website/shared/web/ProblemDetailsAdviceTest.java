package com.ataumutozsoy.website.shared.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Spec 0007, AC-9: an unexpected error is a Problem Details body with only a correlation id — no
 * exception class, message or stack trace (VERIFY round 2, L-1). The log keeps the detail under the
 * same id.
 */
@ExtendWith(OutputCaptureExtension.class)
class ProblemDetailsAdviceTest {

  private static final String INTERNAL_DETAIL = "internal-detail-3c9e jdbc:postgresql://db/website";

  @RestController
  static class FailingController {
    @GetMapping("/api/admin/boom")
    String boom() {
      throw new IllegalStateException(INTERNAL_DETAIL);
    }
  }

  private final MockMvc mvc =
      MockMvcBuilders.standaloneSetup(new FailingController())
          .setControllerAdvice(new ProblemDetailsAdvice())
          .build();

  @Test
  void anUnexpectedErrorShowsOnlyACorrelationId(CapturedOutput output) throws Exception {
    String body =
        mvc.perform(get("/api/admin/boom"))
            .andExpect(status().isInternalServerError())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(500))
            .andExpect(jsonPath("$.trace").doesNotExist())
            .andExpect(jsonPath("$.exception").doesNotExist())
            .andExpect(jsonPath("$.message").doesNotExist())
            .andReturn()
            .getResponse()
            .getContentAsString();

    JsonNode problem = new JsonMapper().readTree(body);
    String correlationId = problem.get("correlationId").asString();
    assertThat(correlationId).matches("[0-9a-f-]{36}");
    assertThat(problem.get("detail").asString()).contains(correlationId);
    assertThat(body)
        .doesNotContain("internal-detail-3c9e")
        .doesNotContain("postgresql")
        .doesNotContain("IllegalStateException")
        .doesNotContain("FailingController");

    assertThat(output.getAll()).contains("correlationId=" + correlationId);
  }
}
