package com.ataumutozsoy.website.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.ataumutozsoy.website.support.PostgresDatabase;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.boot.web.servlet.RegistrationBean;
import org.springframework.context.ApplicationContext;

/**
 * Spec 0015, PB-3 (B-19): the filter-chain error filter runs outside the session filter, which runs
 * outside Spring Security, so a failing session lookup or commit is caught as Problem Details. Read
 * from the running context; Boot registers the session and security filters as delegating proxies
 * whose target name is not public, so the registrations are found by bean name (plan check round 1,
 * L-1).
 */
@SpringBootTest
class FilterChainOrderIT {

  @Autowired ApplicationContext context;

  @BeforeAll
  static void database() {
    PostgresDatabase.ensureStarted();
  }

  @Test
  void theErrorFilterWrapsTheSessionFilterWhichWrapsSecurity() {
    Map<String, RegistrationBean> registrations = context.getBeansOfType(RegistrationBean.class);
    assertThat(registrations)
        .containsKeys(
            "filterChainErrorFilter",
            "sessionRepositoryFilterRegistration",
            "securityFilterChainRegistration");
    RegistrationBean error = registrations.get("filterChainErrorFilter");
    assertThat(error).isInstanceOf(FilterRegistrationBean.class);
    assertThat(((FilterRegistrationBean<?>) error).getFilter())
        .isInstanceOf(FilterChainErrorFilter.class);

    int errorOrder = error.getOrder();
    int sessionOrder = registrations.get("sessionRepositoryFilterRegistration").getOrder();
    int securityOrder = registrations.get("securityFilterChainRegistration").getOrder();

    assertThat(errorOrder).isLessThan(sessionOrder);
    assertThat(sessionOrder).isLessThan(securityOrder);
  }
}
