package server;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import shared.packets.NetworkProtocol;

public class UdpSessionTest {

  @Test
  public void sameHostPlayersHaveSeparateRoutesAndTokens() throws Exception {
    InetAddress host = InetAddress.getLoopbackAddress();
    UdpSession first = new UdpSession(host);
    UdpSession second = new UdpSession(host);
    InetSocketAddress firstEndpoint = new InetSocketAddress(host, 49152);
    InetSocketAddress secondEndpoint = new InetSocketAddress(host, 49153);
    assertNotEquals(first.token(), second.token());
    assertNull(first.endpoint(0));
    assertTrue(first.refresh(firstEndpoint, 0));
    assertTrue(second.refresh(secondEndpoint, 0));
    assertEquals(firstEndpoint, first.endpoint(1));
    assertEquals(secondEndpoint, second.endpoint(1));
  }

  @Test
  public void refreshAcceptsRebindingButRejectsOtherAddressesAndExpires() throws Exception {
    InetAddress host = InetAddress.getLoopbackAddress();
    UdpSession session = new UdpSession(host);
    InetSocketAddress endpoint = new InetSocketAddress(host, 50001);
    InetSocketAddress rebound = new InetSocketAddress(host, 50002);
    assertTrue(session.refresh(endpoint, 0));
    assertTrue(session.refresh(rebound, 1));
    assertFalse(session.refresh(new InetSocketAddress("192.0.2.1", 50003), 2));
    assertEquals(rebound, session.endpoint(3));
    assertNull(session.endpoint(1 + TimeUnit.MILLISECONDS.toNanos(NetworkProtocol.IDLE_TIMEOUT_MS)));
  }
}
