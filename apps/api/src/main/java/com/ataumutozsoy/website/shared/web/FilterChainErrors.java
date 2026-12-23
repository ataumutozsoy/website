package com.ataumutozsoy.website.shared.web;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.firewall.RequestRejectedHandler;
import org.springframework.session.web.http.SessionRepositoryFilter;

/**
 * Errors raised in the filter chain, before any controller, are Problem Details too (spec 0007,
 * AC-9; review round 4, M-1).
 */
@Configuration
public class FilterChainErrors {

  /**
   * Outside the session repository filter, so a failing session lookup or commit is caught here
   * (the session filter's order is Boot's default, {@link SessionRepositoryFilter#DEFAULT_ORDER}).
   */
  @Bean
  FilterRegistrationBean<FilterChainErrorFilter> filterChainErrorFilter() {
    FilterRegistrationBean<FilterChainErrorFilter> registration =
        new FilterRegistrationBean<>(new FilterChainErrorFilter());
    registration.setOrder(SessionRepositoryFilter.DEFAULT_ORDER - 1);
    return registration;
  }

  /**
   * A request the security firewall refuses (a {@code ;}, an encoded {@code ..}, a {@code //}): a
   * 400 Problem Details, written here. Spring Security uses this bean in place of its default,
   * {@code HttpStatusRequestRejectedHandler}, which sends a bare 400 through {@code sendError} and
   * so leaves the body to Boot's error map (spec 0015, B-19).
   */
  @Bean
  RequestRejectedHandler requestRejectedHandler() {
    return (request, response, rejected) ->
        ErrorResponses.write(response, HttpStatus.BAD_REQUEST, "The request was refused.", null);
  }
}
