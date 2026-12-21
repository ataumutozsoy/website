package com.ataumutozsoy.website.auth.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.ataumutozsoy.website.auth.domain.FailedAttempts.Reservation;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/** Spec 0007, AC-5 (R-3): 5 failures per 15 minutes per address, reserved atomically. */
class FailedAttemptsTest {

  static final Duration WINDOW = Duration.ofMinutes(15);
  static final String HOME = "192.0.2.10";
  static final String OTHER = "198.51.100.7";

  /** A clock the test moves by hand. */
  static final class TestClock extends Clock {
    Instant now = Instant.parse("2026-12-21T10:00:00Z");

    void advance(Duration by) {
      now = now.plus(by);
    }

    @Override
    public Instant instant() {
      return now;
    }

    @Override
    public ZoneId getZone() {
      return ZoneId.of("UTC");
    }

    @Override
    public Clock withZone(ZoneId zone) {
      return this;
    }
  }

  final TestClock clock = new TestClock();
  final FailedAttempts attempts = new FailedAttempts(5, WINDOW, clock);

  void fail(String address) {
    assertThat(attempts.reserve(address)).isInstanceOf(Reservation.Granted.class);
    attempts.confirmFailure(address);
  }

  @Test
  void fiveFailuresAreAllowedAndTheSixthIsBlocked() {
    for (int i = 0; i < 5; i++) {
      fail(HOME);
    }

    assertThat(attempts.reserve(HOME)).isInstanceOf(Reservation.Blocked.class);
  }

  @Test
  void theBlockLastsUntilTheOldestFailureLeavesTheWindow() {
    fail(HOME);
    clock.advance(Duration.ofMinutes(4));
    for (int i = 0; i < 4; i++) {
      fail(HOME);
    }

    Reservation blocked = attempts.reserve(HOME);
    assertThat(blocked).isEqualTo(new Reservation.Blocked(Duration.ofMinutes(11)));

    clock.advance(Duration.ofMinutes(11).minusSeconds(1));
    assertThat(attempts.reserve(HOME)).isInstanceOf(Reservation.Blocked.class);
    clock.advance(Duration.ofSeconds(1));
    assertThat(attempts.reserve(HOME)).isInstanceOf(Reservation.Granted.class);
  }

  @Test
  void anotherAddressIsNotBlocked() {
    for (int i = 0; i < 5; i++) {
      fail(HOME);
    }

    assertThat(attempts.reserve(OTHER)).isInstanceOf(Reservation.Granted.class);
  }

  @Test
  void aSuccessClearsTheCount() {
    for (int i = 0; i < 4; i++) {
      fail(HOME);
    }
    attempts.reserve(HOME);
    attempts.clear(HOME);

    for (int i = 0; i < 5; i++) {
      fail(HOME);
    }
    assertThat(attempts.reserve(HOME)).isInstanceOf(Reservation.Blocked.class);
  }

  @Test
  void aReservedSlotIsReleasedAfterAnUnexpectedError() {
    for (int i = 0; i < 5; i++) {
      attempts.reserve(HOME);
      attempts.release(HOME); // the check threw; the slot goes back (A-7)
    }

    assertThat(attempts.reserve(HOME)).isInstanceOf(Reservation.Granted.class);
  }

  @Test
  void pendingReservationsCountTowardsTheLimit() {
    for (int i = 0; i < 5; i++) {
      assertThat(attempts.reserve(HOME)).isInstanceOf(Reservation.Granted.class);
    }

    assertThat(attempts.reserve(HOME)).isInstanceOf(Reservation.Blocked.class);
  }

  @Test
  void anAddressWithNothingLeftIsRemoved() {
    fail(HOME);
    attempts.reserve(OTHER);
    attempts.clear(OTHER);
    assertThat(attempts.trackedAddresses()).isEqualTo(1);

    clock.advance(WINDOW);
    attempts.reserve(HOME);
    attempts.release(HOME);

    assertThat(attempts.trackedAddresses()).isZero(); // round 3, I-3 (A-8)
  }

  @Test
  void twentyParallelAttemptsGetAtMostFiveCredentialChecks() throws Exception {
    int threads = 20;
    ExecutorService pool = Executors.newFixedThreadPool(threads);
    CountDownLatch start = new CountDownLatch(1);
    AtomicInteger checks = new AtomicInteger();
    List<Future<?>> done = new ArrayList<>();
    try {
      for (int i = 0; i < threads; i++) {
        done.add(
            pool.submit(() -> {
              start.await();
              if (attempts.reserve(HOME) instanceof Reservation.Granted) {
                checks.incrementAndGet();
                Thread.sleep(20); // the hash check
                attempts.confirmFailure(HOME);
              }
              return null;
            }));
      }
      start.countDown();
      for (Future<?> f : done) {
        f.get();
      }
    } finally {
      pool.shutdownNow();
    }

    assertThat(checks.get()).isEqualTo(5);
    assertThat(attempts.reserve(HOME)).isInstanceOf(Reservation.Blocked.class);
  }
}
