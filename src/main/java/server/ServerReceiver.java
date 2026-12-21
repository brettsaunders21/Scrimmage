package server;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import javafx.application.Platform;
import shared.gameObjects.players.Player;
import shared.packets.PacketInput;
import shared.packets.PacketJoin;
import shared.packets.PacketReSend;

public class ServerReceiver implements Runnable {

  private final Server server;
  private final Socket socket;
  private final BlockingQueue<String> outgoing = new ArrayBlockingQueue<>(1024);

  public ServerReceiver(Server server, Socket socket) {
    this.server = server;
    this.socket = socket;
  }

  Socket getSocket() {
    return socket;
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
      socket.setSoTimeout(5000);
      String message = input.readLine();
      if (message == null || !message.startsWith("0,")) {
        return;
      }
      PacketJoin join = new PacketJoin(message);
      FutureTask<Player> registration = new FutureTask<>(() -> server.addPlayer(join, this));
      Platform.runLater(registration);
      Player player = registration.get();
      if (player == null) {
        output.println("ERROR,Lobby full or match in progress.");
        return;
      }
      socket.setSoTimeout(0);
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

      while ((message = input.readLine()) != null && !message.equals("LEAVE")) {
        if (message.startsWith("2,")) {
          server.queueInput(player, new PacketInput(message));
        } else if (message.startsWith("9,")) {
          PacketReSend request = new PacketReSend(message);
          Platform.runLater(() -> server.resendObject(this, request.getGameobject()));
        }
      }
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    } catch (IOException | ExecutionException | IllegalArgumentException | IndexOutOfBoundsException ignored) {
    } finally {
      close();
      if (writer != null) {
        writer.interrupt();
      }
      Platform.runLater(() -> server.removePlayer(this));
    }
  }
}
