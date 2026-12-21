package com.ataumutozsoy.website.auth.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ataumutozsoy.website.support.PostgresDatabase;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Spec 0007: the admin API's access rules (AC-6, AC-9). */
@SpringBootTest
@AutoConfigureMockMvc
class AuthIT {

  @Autowired MockMvc mvc;

  @BeforeAll
  static void database() {
    PostgresDatabase.ensureStarted();
  }

  @Test
  void theAdminApiIsDeniedWithoutASession() throws Exception {
    for (String path : new String[] {"/api/admin", "/api/admin/anything", "/api/admin/a/b"}) {
      mvc.perform(get(path))
          .andExpect(status().isUnauthorized())
          .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
          .andExpect(jsonPath("$.status").value(401))
          .andExpect(jsonPath("$.trace").doesNotExist())
          .andExpect(header().string("X-Robots-Tag", "noindex"));
    }
  }

  @Test
  void aStateChangingAdminRequestWithoutACsrfTokenIsRefused() throws Exception {
    // CSRF is checked before authorization (plan A-3): no token → 403, session or not.
    mvc.perform(post("/api/admin/anything"))
        .andExpect(status().isForbidden())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.status").value(403));
  }

  @Test
  void pathsOutsideTheApiAreLeftToTheDispatcher() throws Exception {
    mvc.perform(get("/does-not-exist")).andExpect(status().isNotFound());
  }
}
