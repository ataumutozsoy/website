package com.ataumutozsoy.website.auth.domain;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Failed sign-ins per client address (spec 0007, R-3), kept in memory: a restart clears them.
 *
 * <p>A sign-in first {@linkplain #reserve reserves} a slot, atomically per address: the window's
 * failures plus the reservations still pending may not exceed the limit, so parallel attempts
 * cannot slip past it (plan check round 1, M-2). Once the credential check is done the slot is
 * {@linkplain #confirmFailure confirmed} as a failure, or the address is {@linkplain #clear
 * cleared} on a success, or the slot is {@linkplain #release released} when the check never
 * finished (round 2, L-8). Failures older than the window are pruned on every access, and an
 * address with nothing left is removed (round 3, I-3). A periodic {@linkplain #sweep sweep} removes
 * an address that stopped trying, so the map does not grow with every address that failed once
 * (spec 0015, CB-2).
 */
public final class FailedAttempts {

  /** The answer to a reservation. */
  public sealed interface Reservation {

    /** The slot is held: check the credentials, then confirm, clear or release. */
    record Granted() implements Reservation {}

    /** The address is blocked; its oldest counted failure leaves the window after this long. */
    record Blocked(Duration retryAfter) implements Reservation {}
  }

  private record Entry(List<Instant> failures, int pending) {
    boolean isEmpty() {
      return failures.isEmpty() && pending == 0;
    }
  }

  private final int limit;
  private final Duration window;
  private final Clock clock;
  private final Map<String, Entry> entries = new ConcurrentHashMap<>();

  public FailedAttempts(int limit, Duration window, Clock clock) {
    if (limit < 1 || window.isNegative() || window.isZero()) {
      throw new IllegalArgumentException("rate limit must allow at least one attempt per window");
    }
    this.limit = limit;
    this.window = window;
    this.clock = clock;
  }

  public Reservation reserve(String address) {
    Instant now = clock.instant();
    Reservation[] answer = new Reservation[1];
    entries.compute(
        address,
        (key, current) -> {
          Entry entry = prune(current, now);
          if (entry.failures().size() + entry.pending() >= limit) {
            answer[0] = new Reservation.Blocked(retryAfter(entry, now));
            return entry.isEmpty() ? null : entry;
          }
          answer[0] = new Reservation.Granted();
          return new Entry(entry.failures(), entry.pending() + 1);
        });
    return answer[0];
  }

  /** The reserved attempt failed: it now counts for the window. */
  public void confirmFailure(String address) {
    Instant now = clock.instant();
    entries.compute(
        address,
        (key, current) -> {
          Entry entry = prune(current, now);
          List<Instant> failures = new ArrayList<>(entry.failures());
          failures.add(now);
          return new Entry(List.copyOf(failures), Math.max(0, entry.pending() - 1));
        });
  }

  /** The reserved attempt succeeded: the address's count starts again (R-3). */
  public void clear(String address) {
    Instant now = clock.instant();
    entries.compute(
        address,
        (key, current) -> {
          Entry entry = prune(current, now);
          Entry left = new Entry(List.of(), Math.max(0, entry.pending() - 1));
          return left.isEmpty() ? null : left;
        });
  }

  /** The reserved attempt never reached a verdict: give the slot back. */
  public void release(String address) {
    Instant now = clock.instant();
    entries.compute(
        address,
        (key, current) -> {
          Entry entry = prune(current, now);
          Entry left = new Entry(entry.failures(), Math.max(0, entry.pending() - 1));
          return left.isEmpty() ? null : left;
        });
  }

  /**
   * Removes every address with no failure inside the window and no attempt in flight. Each address
   * is checked atomically, as in {@link #reserve}, so a concurrent attempt is never lost.
   */
  public void sweep() {
    Instant now = clock.instant();
    for (String address : entries.keySet()) {
      entries.computeIfPresent(
          address,
          (key, current) -> {
            Entry entry = prune(current, now);
            return entry.isEmpty() ? null : entry;
          });
    }
  }

  /** How many addresses are held in memory; for tests of the pruning. */
  public int trackedAddresses() {
    return entries.size();
  }

  private Entry prune(Entry current, Instant now) {
    if (current == null) {
      return new Entry(List.of(), 0);
    }
    Instant oldestKept = now.minus(window);
    List<Instant> kept =
        current.failures().stream().filter(failure -> failure.isAfter(oldestKept)).toList();
    return new Entry(kept, current.pending());
  }

  private Duration retryAfter(Entry entry, Instant now) {
    if (entry.failures().isEmpty()) {
      return window; // blocked by attempts still in flight: the most it can take
    }
    Duration left = Duration.between(now, entry.failures().getFirst().plus(window));
    return left.isNegative() || left.isZero() ? Duration.ofSeconds(1) : left;
  }
}
