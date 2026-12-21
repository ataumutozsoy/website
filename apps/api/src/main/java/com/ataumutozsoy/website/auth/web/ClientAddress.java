package com.ataumutozsoy.website.auth.web;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * The visitor's address, as the web saw it (spec 0007, R-3).
 *
 * <p>Only the web sets {@code X-Client-Address}, from its own socket peer, and the API is reachable
 * only from the web (docs/architecture.md, routing rule; plan check round 2, M-1). A forwarding
 * header the visitor sent never reaches here. An empty value is no address (round 3, I-5), and a
 * value that is not an IP address is refused too, so nothing else reaches the sign-in log.
 */
public final class ClientAddress {

  public static final String HEADER = "X-Client-Address";

  /** IPv4, IPv6 (with an optional zone): hex digits, dots, colons and a zone after '%'. */
  private static final Pattern ADDRESS =
      Pattern.compile("[0-9A-Fa-f.:]{2,45}(%[0-9A-Za-z_.-]{1,16})?");

  private ClientAddress() {}

  public static Optional<String> of(HttpServletRequest request) {
    String value = request.getHeader(HEADER);
    if (value == null || !ADDRESS.matcher(value).matches()) {
      return Optional.empty();
    }
    return Optional.of(value);
  }
}
