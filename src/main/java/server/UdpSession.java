package server;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import shared.packets.NetworkProtocol;

final class UdpSession {

  private final String token = UUID.randomUUID().toString();
  private final InetAddress clientAddress;
  private volatile Route route;

  private record Route(InetSocketAddress endpoint, long expiresAt) {}

  UdpSession(InetAddress clientAddress) {
    this.clientAddress = clientAddress;
  }

  String token() {
    return token;
  }

  boolean refresh(InetSocketAddress source, long now) {
    if (!clientAddress.equals(source.getAddress())) {
      return false;
    }
    route = new Route(source, now + TimeUnit.MILLISECONDS.toNanos(NetworkProtocol.IDLE_TIMEOUT_MS));
    return true;
  }

  InetSocketAddress endpoint(long now) {
    Route current = route;
    return current != null && current.expiresAt() > now ? current.endpoint() : null;
  }
}
