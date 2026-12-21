package com.ataumutozsoy.website.auth.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.UuidGenerator;

/** The one admin account (spec 0007, R-1). The password is held only as an Argon2id hash. */
@Entity
@Table(name = "admin_users")
public class AdminUser {

  @Id
  @UuidGenerator(style = UuidGenerator.Style.VERSION_7) // docs/conventions.md, Data rules
  private UUID id;

  @Column(nullable = false, unique = true, length = 64)
  private String username;

  @Column(name = "password_hash", nullable = false)
  private String passwordHash;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  protected AdminUser() {}

  public AdminUser(String username, String passwordHash, Instant now) {
    this.username = username;
    this.passwordHash = passwordHash;
    this.updatedAt = now;
  }

  /** Rotation (R-1): the configured credentials replace the stored ones. */
  public void replaceCredentials(String username, String passwordHash, Instant now) {
    this.username = username;
    this.passwordHash = passwordHash;
    this.updatedAt = now;
  }

  public String username() {
    return username;
  }

  public String passwordHash() {
    return passwordHash;
  }

  public Instant updatedAt() {
    return updatedAt;
  }
}
