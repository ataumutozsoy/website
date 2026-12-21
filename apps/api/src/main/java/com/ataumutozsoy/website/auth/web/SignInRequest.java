package com.ataumutozsoy.website.auth.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

/**
 * The sign-in form (spec 0007, R-2): an empty or over-long field is refused before any credential
 * check. {@link #toString()} never shows the password.
 */
public record SignInRequest(
    @NotBlank(message = "Enter your username")
        @Size(max = 64, message = "Username must be 64 characters or fewer")
        String username,
    @NotEmpty(message = "Enter your password")
        @Size(max = 128, message = "Password must be 128 characters or fewer")
        String password) {

  @Override
  public String toString() {
    return "SignInRequest[username=%s, password=(hidden)]".formatted(username);
  }
}
