package com.ataumutozsoy.website.auth.application;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/** The password hash (docs/security.md: Argon2id) and the auth settings. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({AdminCredentials.class, AuthSettings.class})
public class AuthBeans {

  @Bean
  PasswordEncoder passwordEncoder() {
    return Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();
  }
}
