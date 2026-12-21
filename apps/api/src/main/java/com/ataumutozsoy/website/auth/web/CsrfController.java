package com.ataumutozsoy.website.auth.web;

import java.util.Map;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * A CSRF token for the web's forms (spec 0007, R-5). The body holds the masked token, which the web
 * puts in a hidden field; the cookie holds its other half and is relayed to the browser. No session
 * is created.
 */
@RestController
public class CsrfController {

  @GetMapping("/api/auth/csrf")
  public Map<String, String> csrf(CsrfToken token) {
    return Map.of("token", token.getToken());
  }
}
