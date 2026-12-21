package com.ataumutozsoy.website.auth.persistence;

import com.ataumutozsoy.website.auth.domain.AdminUser;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AdminUserRepository extends JpaRepository<AdminUser, UUID> {

  /** There is one admin (R-1); the oldest row (UUID v7 ids sort by time) is it. */
  Optional<AdminUser> findFirstByOrderByIdAsc();

  Optional<AdminUser> findByUsername(String username);
}
