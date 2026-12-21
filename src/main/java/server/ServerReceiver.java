package server;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import javafx.application.Platform;
import shared.gameObjects.players.Player;
import shared.packets.NetworkProtocol;
import shared.packets.PacketInput;
import shared.packets.PacketJoin;
import shared.packets.PacketReSend;

public class ServerReceiver implements Runnable {

  private static final int MAX_INPUTS_PER_SECOND = 120;
  private static final int MAX_RESENDS_PER_SECOND = 64;
  private static final String[] SKIN_PARTS = {"head", "body", "arm", "leg"};
  private final Server server;
  private final Socket socket;
  private final UdpSession udpSession;
  private final BlockingQueue<String> outgoing = new ArrayBlockingQueue<>(1024);

  public ServerReceiver(Server server, Socket socket) {
    this.server = server;
    this.socket = socket;
    udpSession = new UdpSession(socket.getInetAddress());
  }

  UdpSession udpSession() {
    return udpSession;
  }

  void send(String message) {
    if (!outgoing.offer(message)) {
      close();
    }
  }

  void close() {
    try {
      socket.close();
    } catch (IOException ignored) {
    }
  }

  @Override
  public void run() {
    Thread writer = null;
    try (socket;
         BufferedReader input = new BufferedReader(new InputStreamReader(
             socket.getInputStream(), StandardCharsets.UTF_8));
         PrintWriter output = new PrintWriter(socket.getOutputStream(), true,
             StandardCharsets.UTF_8)) {
      socket.setSoTimeout(NetworkProtocol.JOIN_TIMEOUT_MS);
      String message = NetworkProtocol.readLine(input, NetworkProtocol.MAX_CLIENT_LINE,
          NetworkProtocol.JOIN_TIMEOUT_MS);
      if (message == null || !message.startsWith("0,")) {
        return;
      }
      PacketJoin join = parseJoin(message);
      FutureTask<Player> registration = new FutureTask<>(() -> server.addPlayer(join, this));
      Platform.runLater(registration);
      Player player;
      try {
        player = registration.get(NetworkProtocol.JOIN_TIMEOUT_MS, TimeUnit.MILLISECONDS);
      } finally {
        registration.cancel(false);
      }
      if (player == null) {
        output.println("ERROR,Lobby full or match in progress.");
        return;
      }
      socket.setSoTimeout(NetworkProtocol.IDLE_TIMEOUT_MS);
      writer = new Thread(() -> {
        try {
          while (!socket.isClosed()) {
            output.println(outgoing.take());
            if (output.checkError()) {
              close();
            }
          }
        } catch (InterruptedException e) {
          Thread.currentThread().interrupt();
        }
      }, "LAN server output");
      writer.setDaemon(true);
      writer.start();

      long rateWindow = System.nanoTime();
      int inputs = 0;
      int resends = 0;
      boolean pongSent = false;
      while ((message = NetworkProtocol.readLine(input, NetworkProtocol.MAX_CLIENT_LINE,
          NetworkProtocol.IDLE_TIMEOUT_MS)) != null && !message.equals("LEAVE")) {
        long now = System.nanoTime();
        if (now - rateWindow >= TimeUnit.SECONDS.toNanos(1)) {
          rateWindow = now;
          inputs = 0;
          resends = 0;
          pongSent = false;
        }
        if (message.equals("PING")) {
          if (!pongSent) {
            send("PONG");
            pongSent = true;
          }
        } else if (message.startsWith("2,") && inputs < MAX_INPUTS_PER_SECOND) {
          inputs++;
          server.queueInput(player, parseInput(message, player.getUUID()));
        } else if (message.startsWith("9,") && resends < MAX_RESENDS_PER_SECOND) {
          resends++;
          PacketReSend request = new PacketReSend(message);
          Platform.runLater(() -> server.resendObject(this, request.getGameobject()));
        }
      }
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    } catch (IOException | ExecutionException | TimeoutException | IllegalArgumentException
        | IndexOutOfBoundsException ignored) {
    } finally {
      close();
      if (writer != null) {
        writer.interrupt();
      }
      Platform.runLater(() -> server.removePlayer(this));
    }
  }

  static PacketJoin parseJoin(String message) {
    if (message.split(",", -1).length != 17) {
      throw new IllegalArgumentException("Invalid join fields");
    }
    PacketJoin join = new PacketJoin(message);
    objectIds(join);
    if (!validCoordinate(join.getX()) || !validCoordinate(join.getY())
        || join.getUsername().length() > 64
        || join.getUsername().chars().anyMatch(Character::isISOControl)) {
      throw new IllegalArgumentException("Invalid player details");
    }
    for (int i = 0; i < SKIN_PARTS.length; i++) {
      String image = "/images/player/skin" + join.getPlayerSkin()[i] + "/" + SKIN_PARTS[i] + ".png";
      if (ServerReceiver.class.getResource(image) == null) {
        throw new IllegalArgumentException("Invalid player skin");
      }
    }
    return join;
  }

  static Set<UUID> objectIds(PacketJoin join) {
    return Set.of(join.getClientID(), join.getLegLeftUUID(), join.getLegRightUUID(),
        join.getBodyUUID(), join.getHeadUUID(), join.getArmLeftUUID(), join.getArmRightUUID(),
        join.getHandLeftUUID(), join.getHandRightUUID());
  }

  private static PacketInput parseInput(String message, UUID playerId) {
    if (message.split(",", -1).length != 10) {
      throw new IllegalArgumentException("Invalid input fields");
    }
    PacketInput input = new PacketInput(message);
    if (!playerId.equals(input.getUuid()) || !validCoordinate(input.getX())
        || !validCoordinate(input.getY())) {
      throw new IllegalArgumentException("Invalid player input");
    }
    return input;
  }

  private static boolean validCoordinate(double coordinate) {
    return Math.abs(coordinate) <= 1_000_000;
  }
}
