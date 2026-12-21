package com.ataumutozsoy.website.auth.web;

import jakarta.servlet.DispatcherType;
import org.springframework.boot.security.autoconfigure.actuate.web.servlet.EndpointRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.header.writers.DelegatingRequestMatcherHeaderWriter;
import org.springframework.security.web.header.writers.StaticHeadersWriter;
import org.springframework.security.web.savedrequest.NullRequestCache;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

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

  @Bean
  @Order(2)
  SecurityFilterChain appChain(HttpSecurity http, ProblemResponses problems) throws Exception {
    // The CSRF token lives in a cookie, so nothing is stored on the server before sign-in.
    CookieCsrfTokenRepository csrfTokens = new CookieCsrfTokenRepository();
    csrfTokens.setCookieCustomizer(cookie -> cookie.secure(true).sameSite("Strict"));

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
