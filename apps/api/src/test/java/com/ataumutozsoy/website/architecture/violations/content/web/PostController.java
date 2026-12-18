package com.ataumutozsoy.website.architecture.violations.content.web;

import com.ataumutozsoy.website.architecture.violations.content.persistence.PostRepository;

/** Fixture: breaks forbidden dependency 2 (controller → repository). */
public class PostController {
  PostRepository repository = new PostRepository();
}
