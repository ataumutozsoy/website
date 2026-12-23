package com.ataumutozsoy.website.shared.health;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;

/**
 * Spec 0014, CB-1: the health check bounds itself. A database that accepts the TCP connection and
 * never answers (a paused container) is reported DOWN within the web's budget, whatever the main
 * pool's timeouts are. Fast refusals prove no timeout, so this case is the one that does.
 */
class DatabaseHealthIndicatorTest {

  /** The web gives up after 2 s (api-status.ts); leave margin for the HTTP round trip. */
  private static final Duration BUDGET = Duration.ofMillis(1500);

  private final List<Socket> accepted = new CopyOnWriteArrayList<>();
  private ServerSocket silentServer;
  private DatabaseHealthIndicator indicator;

  @AfterEach
  void close() throws IOException {
    if (indicator != null) {
      indicator.destroy();
    }
    for (Socket socket : accepted) {
      socket.close();
    }
    if (silentServer != null) {
      silentServer.close();
    }
  }

  @Test
  void aServerThatAcceptsAndNeverAnswersIsDownWithinTheBudget() throws Exception {
    silentServer = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
    Thread acceptor =
        new Thread(() -> {
          try {
            while (!silentServer.isClosed()) {
              accepted.add(silentServer.accept()); // accept, then never write a byte
            }
          } catch (IOException closed) {
            // the test is over
          }
        });
    acceptor.setDaemon(true);
    acceptor.start();
    indicator =
        new DatabaseHealthIndicator(
            details("jdbc:postgresql://127.0.0.1:" + silentServer.getLocalPort() + "/website"));

    long started = System.nanoTime();
    Health health = indicator.health();
    Duration took = Duration.ofNanos(System.nanoTime() - started);

    assertThat(health.getStatus()).isEqualTo(Status.DOWN);
    assertThat(took).isLessThan(BUDGET);
  }

  private static JdbcConnectionDetails details(String url) {
    return new JdbcConnectionDetails() {
      @Override
      public String getUsername() {
        return "website";
      }

      @Override
      public String getPassword() {
        return "not-used";
      }

      @Override
      public String getJdbcUrl() {
        return url;
      }
    };
  }
}
