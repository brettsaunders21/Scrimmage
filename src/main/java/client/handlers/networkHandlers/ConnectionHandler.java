package client.handlers.networkHandlers;

import client.main.Client;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.BindException;
import java.net.ConnectException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicReference;
import javafx.application.Platform;
import javafx.scene.control.Alert;
import shared.gameObjects.players.Player;
import shared.handlers.levelHandler.Map;
import shared.packets.PacketJoin;
import shared.util.Path;

public class ConnectionHandler extends Thread {

  final BlockingQueue<String> control = new LinkedBlockingQueue<>();
  final AtomicReference<String> latestState = new AtomicReference<>();
  private final BlockingQueue<String> outgoing = new ArrayBlockingQueue<>(120);
  private final String address;
  private final String join;
  private final Socket socket = new Socket();
  private volatile DatagramSocket udpSocket;
  private volatile boolean leaving;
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
    try (socket) {
      if (address.isEmpty()) {
        throw new UnknownHostException();
      }
      socket.connect(new InetSocketAddress(address, 4445), 5000);
      socket.setSoTimeout(5000);
      BufferedReader input = new BufferedReader(new InputStreamReader(
          socket.getInputStream(), StandardCharsets.UTF_8));
      PrintWriter output = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8);
      output.println(join);
      String message = input.readLine();
      if (message != null && message.startsWith("ERROR,")) {
        failure = message.substring("ERROR,".length());
        return;
      }
      if (!"JOINED".equals(message)) {
        failure = "This server did not accept the join. Check that both games are the same version.";
        return;
      }
      socket.setSoTimeout(0);
      udpSocket = new DatagramSocket(4446);
      Thread receiver = new Thread(this::receiveState, "LAN client UDP");
      receiver.setDaemon(true);
      receiver.start();
      writer = new Thread(() -> writeMessages(output), "LAN client output");
      writer.setDaemon(true);
      writer.start();
      Platform.runLater(() -> {
        if (Client.connectionHandler == this && !leaving) {
          Client.multiplayer = true;
          Client.settings.setMultiplayer(true);
        }
      });
      while ((message = input.readLine()) != null) {
        control.add(message);
      }
    } catch (SocketTimeoutException e) {
      failure = "The LAN server did not respond in time. Check the address and host firewall.";
    } catch (ConnectException e) {
      failure = "Connection refused. Start ScrimmageServer and check TCP port 4445 on the host.";
    } catch (UnknownHostException e) {
      failure = "Enter the LAN address shown in the server window.";
    } catch (BindException e) {
      failure = "Could not listen on UDP port 4446. Close any other Scrimmage client on this machine.";
    } catch (IOException ignored) {
    } finally {
      if (writer != null) {
        writer.interrupt();
      }
      if (udpSocket != null) {
        udpSocket.close();
      }
      String error = failure;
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

  private void writeMessages(PrintWriter output) {
    try {
      while (!socket.isClosed()) {
        String message = outgoing.take();
        output.println(message);
        if (message.equals("LEAVE") || output.checkError()) {
          socket.close();
        }
      }
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    } catch (IOException ignored) {
    }
  }

  private void receiveState() {
    byte[] buffer = new byte[65507];
    while (!udpSocket.isClosed()) {
      DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
      try {
        udpSocket.receive(packet);
        if (socket.getInetAddress().equals(packet.getAddress())) {
          latestState.set(new String(buffer, 0, packet.getLength(), StandardCharsets.UTF_8));
        }
      } catch (IOException e) {
        return;
      }
    }
  }

  public void end() {
    leaving = true;
    outgoing.clear();
    outgoing.offer("LEAVE");
    if (udpSocket != null) {
      udpSocket.close();
    } else {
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
