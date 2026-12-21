package com.ataumutozsoy.website.auth.application;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Ends every stored session (spec 0007, R-1: a credential change ends them all). There is one
 * admin, so every row goes, whatever username it was stored under (plan check round 1, L-1).
 */
@Service
public class AdminSessions {

  private final JdbcTemplate jdbc;

  public AdminSessions(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  /** Returns how many sessions ended. */
  public int endAll() {
    return jdbc.update("DELETE FROM spring_session");
  }
}
