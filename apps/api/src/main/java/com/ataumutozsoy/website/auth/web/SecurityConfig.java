package com.ataumutozsoy.website.auth.web;

import com.ataumutozsoy.website.auth.application.AuthSettings;
import jakarta.servlet.DispatcherType;
import java.time.Clock;
import java.util.List;
import org.springframework.boot.security.autoconfigure.actuate.web.servlet.EndpointRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.header.writers.DelegatingRequestMatcherHeaderWriter;
import org.springframework.security.web.header.writers.StaticHeadersWriter;
import org.springframework.security.web.savedrequest.NullRequestCache;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.session.web.http.DefaultCookieSerializer;

/**
 * Who may call what (docs/security.md, AuthN/AuthZ; spec 0007, R-5, R-7).
 *
 * <p>Two chains. The management chain comes first and only matches actuator endpoints, which stay
 * open on their own unpublished port (spec 0001, AC-11). The app chain comes last and matches
 * everything else: {@code /api/admin/**} is denied without a session (default deny), the sign-in
 * endpoints are open, and every other path is left to the dispatcher, so unknown paths stay 404
 * (plan check round 1, M-3).
 */
@Configuration
public class SecurityConfig {

  private static final PathPatternRequestMatcher.Builder PATHS =
      PathPatternRequestMatcher.withDefaults();

  /** Responses that admin pages and the admin API send, kept out of search engines (R-7). */
  static final RequestMatcher ADMIN_API =
      new OrRequestMatcher(PATHS.matcher("/api/auth/**"), PATHS.matcher("/api/admin/**"));

  @Bean
  @Order(1)
  SecurityFilterChain managementChain(HttpSecurity http) throws Exception {
    http.securityMatcher(EndpointRequest.toAnyEndpoint())
        .authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
        .csrf(csrf -> csrf.disable()) // read-only health report; no session, no form
        .requestCache(cache -> cache.requestCache(new NullRequestCache()))
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .logout(logout -> logout.disable());
    return http.build();
  }

  /** The CSRF token lives in an HttpOnly cookie, so nothing is stored before sign-in. */
  @Bean
  CsrfTokenRepository csrfTokenRepository() {
    CookieCsrfTokenRepository csrfTokens = new CookieCsrfTokenRepository();
    csrfTokens.setCookieCustomizer(cookie -> cookie.secure(true).sameSite("Strict"));
    return csrfTokens;
  }

  /**
   * The session cookie (R-4: {@code HttpOnly}, {@code Secure}, {@code SameSite=Strict}), set here
   * rather than through {@code server.servlet.session.cookie}: Boot reads those only with an
   * embedded server, and without one (a mock servlet context, a war) it copies the servlet
   * container's defaults instead.
   */
  @Bean
  DefaultCookieSerializer cookieSerializer() {
    DefaultCookieSerializer cookies = new DefaultCookieSerializer();
    cookies.setCookieName("SESSION");
    cookies.setCookiePath("/");
    cookies.setUseHttpOnlyCookie(true);
    cookies.setUseSecureCookie(true);
    cookies.setSameSite("Strict");
    return cookies;
  }

  /**
   * Where the sign-in endpoint saves the context, and the chain loads it from; a stored context
   * that can no longer be read counts as none (spec 0015, CB-1).
   */
  @Bean
  SecurityContextRepository securityContextRepository(Clock clock) {
    return new ReadableSessionContextRepository(new HttpSessionSecurityContextRepository(), clock);
  }

  /** What a sign-in made in a controller must do itself (plan check round 1, M-1). */
  @Bean
  SessionAuthenticationStrategy sessionAuthenticationStrategy(CsrfTokenRepository csrfTokens) {
    return new CompositeSessionAuthenticationStrategy(
        List.of(
            new ChangeSessionIdAuthenticationStrategy(),
            new CsrfAuthenticationStrategy(csrfTokens)));
  }

  @Bean
  @Order(2)
  SecurityFilterChain appChain(
      HttpSecurity http,
      ProblemResponses problems,
      CsrfTokenRepository csrfTokens,
      SecurityContextRepository contexts,
      AuthSettings settings,
      Clock clock)
      throws Exception {
    http.authorizeHttpRequests(requests ->
            requests
                .dispatcherTypeMatchers(DispatcherType.ERROR)
                .permitAll()
                .requestMatchers(HttpMethod.GET, "/api/auth/csrf")
                .permitAll()
                .requestMatchers(HttpMethod.POST, "/api/auth/session")
                .permitAll()
                .requestMatchers("/api/auth/**", "/api/admin/**")
                .authenticated()
                .anyRequest()
                .permitAll())
        .csrf(csrf -> csrf.csrfTokenRepository(csrfTokens))
        .securityContext(context -> context.securityContextRepository(contexts))
        // Created here, never a bean, so it runs only inside this chain (round 2, L-3).
        .addFilterBefore(
            new AbsoluteSessionTimeoutFilter(settings.absoluteTimeout(), clock),
            SecurityContextHolderFilter.class)
        // No saved request: an anonymous 401 never creates a stored session (round 1, M-1).
        .requestCache(cache -> cache.requestCache(new NullRequestCache()))
        // Sign-out is DELETE /api/auth/session only (plan check round 2, L-7).
        .logout(logout -> logout.disable())
        .httpBasic(basic -> basic.disable())
        .formLogin(form -> form.disable())
        .exceptionHandling(errors ->
            errors
                .authenticationEntryPoint(problems::unauthorized)
                .accessDeniedHandler(problems::forbidden))
        .headers(headers ->
            headers.addHeaderWriter(
                new DelegatingRequestMatcherHeaderWriter(
                    ADMIN_API, new StaticHeadersWriter("X-Robots-Tag", "noindex"))));
    return http.build();
  }
}
