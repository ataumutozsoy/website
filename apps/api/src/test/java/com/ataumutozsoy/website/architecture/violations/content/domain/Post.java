package com.ataumutozsoy.website.architecture.violations.content.domain;

import com.ataumutozsoy.website.architecture.violations.content.web.PostController;
import org.springframework.http.ResponseEntity;

/** Fixture: breaks forbidden dependency 3 (domain → web types). */
public class Post {
  PostController controller;
  ResponseEntity<String> response;
}
