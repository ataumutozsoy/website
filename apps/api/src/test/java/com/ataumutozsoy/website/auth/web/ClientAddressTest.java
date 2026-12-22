package com.ataumutozsoy.website.auth.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;

/** Spec 0007, R-3: the counted address is the one the web set, and only an IP address. */
class ClientAddressTest {

  static MockHttpServletRequest request(String value) {
    MockHttpServletRequest request = new MockHttpServletRequest();
    if (value != null) {
      request.addHeader(ClientAddress.HEADER, value);
    }
    return request;
  }

  @ParameterizedTest
  @ValueSource(strings = {"192.0.2.10", "::1", "2001:db8::7", "::ffff:192.0.2.1", "fe80::1%eth0"})
  void anIpAddressIsTaken(String address) {
    assertThat(ClientAddress.of(request(address))).contains(address);
  }

  @ParameterizedTest
  @ValueSource(strings = {"", " ", "evil.example", "1.2.3.4, 5.6.7.8", "1.2.3.4\nforged=1"})
  void anythingElseIsNoAddress(String value) {
    assertThat(ClientAddress.of(request(value))).isEmpty();
  }

  @Test
  void noHeaderIsNoAddress() {
    assertThat(ClientAddress.of(request(null))).isEmpty();
  }

  @Test
  void aForwardingHeaderIsIgnored() {
    MockHttpServletRequest request = request(null);
    request.addHeader("X-Forwarded-For", "203.0.113.5");
    request.setRemoteAddr("203.0.113.6");

    assertThat(ClientAddress.of(request)).isEmpty();
  }
}
