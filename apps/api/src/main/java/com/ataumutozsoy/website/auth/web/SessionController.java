package com.ataumutozsoy.website.auth.web;

import com.ataumutozsoy.website.auth.application.SignInResult;
import com.ataumutozsoy.website.auth.application.SignInService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Sign-in, the signed-in admin, and sign-out (spec 0007, R-2, R-4, R-5, R-6).
 *
 * <p>Spring Security 7 does nothing for a sign-in made in a controller, so this one does it all
 * (plan check round 1, M-1): a new session id and a new CSRF token, the security context saved to
 * the session, and the sign-in time for the absolute limit. There is no "return to" address: the
 * answer is the same whatever the request carried (R-2).
 */
@RestController
public class SessionController {

  private final SignInService signIns;
  private final SessionAuthenticationStrategy sessionStrategy;
  private final SecurityContextRepository contexts;
  private final Clock clock;

  public SessionController(
      SignInService signIns,
      SessionAuthenticationStrategy sessionStrategy,
      SecurityContextRepository contexts,
      Clock clock) {
    this.signIns = signIns;
    this.sessionStrategy = sessionStrategy;
    this.contexts = contexts;
    this.clock = clock;
  }

  @PostMapping("/api/auth/session")
  public Map<String, String> signIn(
      @Valid @RequestBody SignInRequest form,
      HttpServletRequest request,
      HttpServletResponse response) {
    String address = ClientAddress.of(request).orElseThrow(SignInProblems.NoClientAddress::new);
    return switch (signIns.signIn(form.username(), form.password(), address)) {
      case SignInResult.SignedIn signedIn -> {
        startSession(signedIn.username(), request, response);
        yield Map.of("username", signedIn.username());
      }
      case SignInResult.Rejected rejected -> throw new SignInProblems.Rejected();
      case SignInResult.Blocked blocked ->
          throw new SignInProblems.TooManyAttempts(blocked.retryAfter());
    };
  }

  @GetMapping("/api/auth/session")
  public Map<String, String> current(Authentication authentication) {
    return Map.of("username", authentication.getName());
  }

  @DeleteMapping("/api/auth/session")
  public ResponseEntity<Void> signOut(HttpServletRequest request) {
    HttpSession session = request.getSession(false);
    if (session != null) {
      session.invalidate(); // deletes the stored session at once (R-6)
    }
    SecurityContextHolder.clearContext();
    return ResponseEntity.noContent().build();
  }

  private void startSession(
      String username, HttpServletRequest request, HttpServletResponse response) {
    Authentication authentication =
        UsernamePasswordAuthenticationToken.authenticated(
            username, null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
    // A session from before sign-in gets a new id; the CSRF token is replaced (R-4).
    sessionStrategy.onAuthentication(authentication, request, response);
    SecurityContext context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(authentication);
    SecurityContextHolder.setContext(context);
    contexts.saveContext(context, request, response);
    request
        .getSession()
        .setAttribute(AbsoluteSessionTimeoutFilter.SIGNED_IN_AT, clock.instant().toEpochMilli());
  }
}
