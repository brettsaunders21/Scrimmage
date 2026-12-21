package shared.packets;

import java.io.BufferedReader;
import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.concurrent.TimeUnit;

public final class NetworkProtocol {

  public static final int JOIN_TIMEOUT_MS = 5000;
  public static final int IDLE_TIMEOUT_MS = 20_000;
  public static final int KEEPALIVE_MS = 4000;
  public static final int MAX_CLIENT_LINE = 1024;
  public static final int MAX_SERVER_LINE = 128 * 1024;
  public static final int MAX_DATAGRAM = 65_507;
  public static final String UDP_PREFIX = "UDP,";
  public static final int UDP_HELLO_LENGTH = UDP_PREFIX.length() + 36;

  private NetworkProtocol() {
  }

  public static int port() {
    int port = Integer.parseInt(System.getProperty("scrimmage.port", "4445"));
    if (port < 1 || port > 65_535) {
      throw new IllegalArgumentException("scrimmage.port must be in 1–65535");
    }
    return port;
  }

  public static String readLine(BufferedReader reader, int limit, int timeoutMillis)
      throws IOException {
    long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMillis);
    StringBuilder line = new StringBuilder();
    int next;
    while ((next = reader.read()) != -1) {
      if (System.nanoTime() >= deadline) {
        throw new SocketTimeoutException("Incomplete network message");
      }
      if (next == '\n') {
        int length = line.length();
        if (length > 0 && line.charAt(length - 1) == '\r') {
          line.setLength(length - 1);
        }
        return line.toString();
      }
      if (line.length() == limit) {
        throw new IOException("Network message exceeds length limit");
      }
      line.append((char) next);
    }
    return null;
  }
}
