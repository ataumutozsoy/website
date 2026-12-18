package com.ataumutozsoy.website.architecture.violations.content.application;

import com.ataumutozsoy.website.architecture.violations.auth.application.SessionStore;

/** Fixture: breaks forbidden dependency 4 (content → auth internals). */
public class PostService {
  SessionStore sessions;
}
