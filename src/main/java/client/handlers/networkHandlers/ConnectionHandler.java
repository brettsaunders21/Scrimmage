package client.handlers.networkHandlers;

import client.main.Client;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ConnectException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.PortUnreachableException;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javafx.application.Platform;
import javafx.scene.control.Alert;
import shared.gameObjects.players.Player;
import shared.handlers.levelHandler.Map;
import shared.packets.NetworkProtocol;
import shared.packets.PacketJoin;
import shared.util.Path;

public class ConnectionHandler extends Thread {

  final BlockingQueue<String> control = new ArrayBlockingQueue<>(1024);
  final AtomicReference<String> latestState = new AtomicReference<>();
  private final BlockingQueue<String> outgoing = new ArrayBlockingQueue<>(120);
  private final String address;
  private final String join;
  private final Socket socket = new Socket();
  private volatile DatagramSocket udpSocket;
  private volatile boolean leaving;
  private volatile long lastUdpReply;
  private volatile boolean udpTimedOut;
  int mapGeneration = -1;
  long stateSequence = -1;
  long matchDeadline;

  public ConnectionHandler(String address) {
    super("LAN client connection");
    setDaemon(true);
    this.address = address.trim();
    Player player = Client.levelHandler.getClientPlayer();
    join = new PacketJoin(player.getUUID(), Client.settings.getUsername(), player.getX(),
        player.getY(), player.getLegLeft().getUUID(), player.getLegRight().getUUID(),
        player.getBody().getUUID(), player.getHead().getUUID(), player.getArmLeft().getUUID(),
        player.getArmRight().getUUID(), player.getHandLeft().getUUID(),
        player.getHandRight().getUUID(), player.getCurrentSkin()).getString();
  }

  @Override
  public void run() {
    String failure = "Connection to the LAN server was lost.";
    Thread writer = null;
    int port = 4445;
    try (socket) {
      port = NetworkProtocol.port();
      if (address.isEmpty()) {
        throw new UnknownHostException();
      }
      socket.connect(new InetSocketAddress(address, port), NetworkProtocol.JOIN_TIMEOUT_MS);
      socket.setSoTimeout(NetworkProtocol.JOIN_TIMEOUT_MS);
      BufferedReader input = new BufferedReader(new InputStreamReader(
          socket.getInputStream(), StandardCharsets.UTF_8));
      PrintWriter output = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8);
      output.println(join);
      String message = NetworkProtocol.readLine(input, NetworkProtocol.MAX_CLIENT_LINE,
          NetworkProtocol.JOIN_TIMEOUT_MS);
      if (message != null && message.startsWith("ERROR,")) {
        failure = message.substring("ERROR,".length());
        return;
      }
      if (message == null || !message.startsWith("JOINED,")
          || message.length() != "JOINED,".length() + 36) {
        failure = "This server did not accept the join. Check that both games are the same version.";
        return;
      }
      String hello = NetworkProtocol.UDP_PREFIX + UUID.fromString(message.substring(7));
      socket.setSoTimeout(NetworkProtocol.IDLE_TIMEOUT_MS);
      DatagramSocket udp = new DatagramSocket();
      udpSocket = udp;
      udp.connect(socket.getInetAddress(), port);
      lastUdpReply = System.nanoTime();
      Thread receiver = new Thread(() -> receiveState(udp, hello), "LAN client UDP");
      receiver.setDaemon(true);
      receiver.start();
      writer = new Thread(() -> writeMessages(output, udp, hello), "LAN client output");
      writer.setDaemon(true);
      writer.start();
      Platform.runLater(() -> {
        if (Client.connectionHandler == this && !leaving) {
          Client.multiplayer = true;
          Client.settings.setMultiplayer(true);
        }
      });
      while ((message = NetworkProtocol.readLine(input, NetworkProtocol.MAX_SERVER_LINE,
          NetworkProtocol.IDLE_TIMEOUT_MS)) != null) {
        if (!message.equals("PONG") && !control.offer(message)) {
          break;
        }
      }
    } catch (SocketTimeoutException e) {
      failure = "The LAN server did not respond in time. Check the address and host firewall.";
    } catch (ConnectException e) {
      failure = "Connection refused. Start ScrimmageServer and check TCP port " + port + " on the host.";
    } catch (UnknownHostException e) {
      failure = "Enter the LAN address shown in the server window.";
    } catch (IllegalArgumentException e) {
      failure = "Invalid multiplayer port or an incompatible server response.";
    } catch (IOException ignored) {
    } finally {
      if (writer != null) {
        writer.interrupt();
      }
      if (udpSocket != null) {
        udpSocket.close();
      }
      String error = udpTimedOut ? "No UDP reply from the server. Check UDP port " + port
          + " on the host." : failure;
      Platform.runLater(() -> {
        if (Client.connectionHandler == this) {
          leaveGame();
          if (!leaving) {
            new Alert(Alert.AlertType.ERROR, error).show();
          }
        }
      });
    }
  }

  private void writeMessages(PrintWriter output, DatagramSocket udp, String hello) {
    byte[] bytes = hello.getBytes(StandardCharsets.US_ASCII);
    DatagramPacket packet = new DatagramPacket(bytes, bytes.length);
    long nextKeepalive = System.nanoTime();
    try {
      while (!socket.isClosed()) {
        long now = System.nanoTime();
        if (!leaving && now >= nextKeepalive) {
          if (now - lastUdpReply >= TimeUnit.MILLISECONDS.toNanos(NetworkProtocol.IDLE_TIMEOUT_MS)) {
            udpTimedOut = true;
            break;
          }
          try {
            udp.send(packet);
          } catch (PortUnreachableException ignored) {
          }
          output.println("PING");
          nextKeepalive = now + TimeUnit.MILLISECONDS.toNanos(NetworkProtocol.KEEPALIVE_MS);
        }
        String message = outgoing.poll(Math.max(0, nextKeepalive - System.nanoTime()),
            TimeUnit.NANOSECONDS);
        if (message != null) {
          output.println(message);
        }
        if ("LEAVE".equals(message) || output.checkError()) {
          break;
        }
      }
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    } catch (IOException ignored) {
    } finally {
      try {
        socket.close();
      } catch (IOException ignored) {
      }
    }
  }

  private void receiveState(DatagramSocket udp, String hello) {
    byte[] buffer = new byte[NetworkProtocol.MAX_DATAGRAM];
    while (!udp.isClosed()) {
      DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
      try {
        udp.receive(packet);
        String message = new String(buffer, 0, packet.getLength(), StandardCharsets.UTF_8);
        if (message.equals(hello)) {
          lastUdpReply = System.nanoTime();
        } else if (!message.startsWith(NetworkProtocol.UDP_PREFIX)) {
          latestState.set(message);
        }
      } catch (PortUnreachableException ignored) {
      } catch (IOException e) {
        return;
      }
    }
  }

  public void end() {
    leaving = true;
    outgoing.clear();
    outgoing.offer("LEAVE");
    if (udpSocket == null) {
      try {
        socket.close();
      } catch (IOException ignored) {
      }
    }
    leaveGame();
  }

  private void leaveGame() {
    Client.connectionHandler = null;
    Client.multiplayer = false;
    Client.settings.setMultiplayer(false);
    Client.pendingInputs.clear();
    Client.inputSequenceNumber = 0;
    Client.sendUpdate = false;
    Client.timeRemaining = 0;
    Client.levelHandler.removeRemotePlayers();
    Client.levelHandler.getClientPlayer().resetAfterMatch();
    Client.levelHandler.changeMap(
        new Map("menus/main_menu.map", Path.convert("src/main/resources/menus/main_menu.map")),
        true, false);
  }

  public void send(String data) {
    if (!leaving) {
      outgoing.offer(data);
    }
  }
}
