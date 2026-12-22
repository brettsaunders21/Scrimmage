package client.handlers.networkHandlers;

import client.main.Client;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.UUID;
import shared.gameObjects.GameObject;
import shared.gameObjects.objects.hazard.ArenaHazard;
import shared.gameObjects.Utils.TimePosition;
import shared.gameObjects.players.Limbs.Arm;
import shared.gameObjects.players.Player;
import shared.gameObjects.weapons.Weapon;
import shared.handlers.levelHandler.Map;
import shared.packets.PacketAward;
import shared.packets.PacketDelete;
import shared.packets.PacketGameState;
import shared.packets.PacketInput;
import shared.packets.PacketMap;
import shared.packets.PacketReSend;
import shared.util.Path;
import shared.util.maths.Vector2;

public class ClientNetworkManager {

  /**
   * Client side smoothing methods to be used
   */
  private static final boolean prediction = false;
  private static final boolean reconciliation = true;
  private static final boolean setStateSnap = true;
  private static final boolean entity_interpolation = true;

  /**
   * Loops through all gameobjects and interpolates between states recieved by server to smooth
   * movement
   */
  public static void interpolateEntities() {
    Timestamp now = new Timestamp(System.currentTimeMillis() - (1000 / 60));
    //Need to calculate render timestamp

    Client.levelHandler.getGameObjects().forEach((key, gameObject) -> {
      //Find the two authoritative positions surrounding the rendering timestamp
      ArrayList<TimePosition> buffer = gameObject.getPositionBuffer();

      if (!gameObject.getUUID().equals(Client.levelHandler.getClientPlayer().getUUID()) && buffer != null
          && buffer.size() > 0) {

        //Drop older positions
        while (buffer.size() >= 2 && buffer.get(1).getTimestamp().before(now)) {
          buffer.remove(0);
        }

        //Interpolate between the two surrounding  authoritative  positions to smooth motion
        if (buffer.size() >= 2 && buffer.get(0).getTimestamp().before(now) && now
            .before(buffer.get(1).getTimestamp())) {
          Vector2 pos0 = buffer.get(0).getPosition();
            Vector2 pos1 = buffer.get(1).getPosition();
          Long t0 = buffer.get(0).getTimestamp().getTime();
          Long t1 = buffer.get(1).getTimestamp().getTime();
          Long tnow = now.getTime();

          gameObject
              .setX(pos0.getX() + (pos1.getX() - pos0.getX()) * (tnow - t0) / (t1 - t0));
          gameObject
              .setY(pos0.getY() + (pos1.getY() - pos0.getY()) * (tnow - t0) / (t1 - t0));
        } else if (buffer.get(0).getTimestamp().before(now)) {
          Vector2 latest = buffer.get(buffer.size() - 1).getPosition();
          gameObject.setX(latest.getX());
          gameObject.setY(latest.getY());
        }
      }
    });
  }

  /**
   * Receives last processed input and reapplies inputs not yet seen by the server
   *
   * @param lastProcessedInput Last input processed by server
   */
  public static void serverReconciliation(int lastProcessedInput) {
    int j = 0;
    // Server Reconciliation. Re-apply all the inputs not yet processed by
    // the server.
    while (j < Client.pendingInputs.size()) {
      if (Client.pendingInputs.get(j).getInputSequenceNumber() <= lastProcessedInput) {
        // Already processed. Its effect is already taken into account into the world update
        // we just got so drop it
        Client.pendingInputs.remove(j);
      } else {
        Player player = Client.levelHandler.getClientPlayer();
        PacketInput input = Client.pendingInputs.get(j);
        // Not processed by the server yet. Re-apply it.
        player.mouseY = input.getY();
        player.mouseX = input.getX();
        player.jumpKey = input.isJumpKey();
        player.leftKey = input.isLeftKey();
        player.rightKey = input.isRightKey();
        player.click = false; // Don't want extra bullets
        player.applyMultiplayerInput();
        j++;
      }
    }
  }

  /**
   * Processes the Packets received by server DeletePacket - Delete game objects GameStatePacket -
   * Set state of game objects Tell server about any unseen game objects to resend
   */
  public static void processServerPackets() {
    ConnectionHandler connection = Client.connectionHandler;
    String message;
    while ((message = connection.control.poll()) != null) {
      try {
        processControlPacket(connection, message);
      } catch (IllegalArgumentException | IndexOutOfBoundsException | ClassCastException ignored) {
      }
    }
    String state = connection.latestState.getAndSet(null);
    if (state != null) {
      String[] fields = state.split(",", 3);
      if (fields.length == 3 && fields[0].equals(Integer.toString(connection.mapGeneration))
          && fields[2].startsWith("7,")) {
        try {
          long sequence = Long.parseLong(fields[1]);
          if (sequence > connection.stateSequence) {
            connection.stateSequence = sequence;
            processPacket(connection, fields[2]);
          }
        } catch (NumberFormatException ignored) {
        }
      }
    }
    Client.timeRemaining = (int) Math.max(0,
        (connection.matchDeadline - System.nanoTime() + 999_999_999L) / 1_000_000_000L);
  }

  private static void processControlPacket(ConnectionHandler connection, String message) {
    if (message.startsWith("HAZARD_PHASE,")) {
      String[] fields = message.split(",");
      GameObject object = Client.levelHandler.getGameObjects().get(UUID.fromString(fields[1]));
      if (object instanceof ArenaHazard hazard) {
        hazard.applyPhase(ArenaHazard.Phase.valueOf(fields[2]));
      }
    } else if (message.startsWith("OBJECT,")) {
      createGameObjects(Base64.getDecoder().decode(message.substring(7)));
      Client.levelHandler.processToCreate();
    } else if (message.startsWith("SCORE,")) {
      String[] fields = message.split(",");
      Player player = Client.levelHandler.getPlayers().get(UUID.fromString(fields[1]));
      if (player != null) {
        player.setScore(Integer.parseInt(fields[2]));
      }
    } else if (message.startsWith("PLAYER_LEFT,")) {
      UUID id = UUID.fromString(message.substring(12));
      Player player = Client.levelHandler.getPlayers().get(id);
      if (player != null) {
        Client.levelHandler.removePlayer(player);
      }
    } else if (message.startsWith("COMBAT_PLAYER,")) {
      String[] fields = message.split(",");
      Player player = Client.levelHandler.getPlayers().get(UUID.fromString(fields[1]));
      if (player != null) {
        player.applyCombatState(Integer.parseInt(fields[2]), Boolean.parseBoolean(fields[3]),
            Integer.parseInt(fields[4]), Boolean.parseBoolean(fields[5]),
            Double.parseDouble(fields[6]), Double.parseDouble(fields[7]));
      }
    } else if (message.startsWith("COMBAT_WEAPON,")) {
      String[] fields = message.split(",");
      GameObject object = Client.levelHandler.getGameObjects().get(UUID.fromString(fields[1]));
      if (object instanceof Weapon weapon) {
        Player owner = fields[2].isEmpty() ? null
            : Client.levelHandler.getPlayers().get(UUID.fromString(fields[2]));
        weapon.applyCombatState(owner, Integer.parseInt(fields[3]));
      }
    } else {
      processPacket(connection, message);
    }
  }

  private static void processPacket(ConnectionHandler connection, String message) {
      try {
        int messageID = Integer.parseInt(message.substring(0, message.indexOf(',')));
        switch (messageID) {
          case 8:
            PacketDelete delete = new PacketDelete(message);
            GameObject deleteObject = Client.levelHandler.getGameObjects()
                .get(delete.getGameobject());
            if (deleteObject != null) {
              Client.levelHandler.removeGameObject(deleteObject);
            }
            break;
          case 3:
            PacketMap map = new PacketMap(message);
            connection.mapGeneration = map.getGeneration();
            connection.stateSequence = -1;
            connection.matchDeadline = map.getSeconds() == 0 ? 0
                : System.nanoTime() + map.getSeconds() * 1_000_000_000L;
            Client.pendingInputs.clear();
            Client.levelHandler.getGameObjects().values().forEach(object -> {
              if (object.getPositionBuffer() != null) {
                object.getPositionBuffer().clear();
              }
            });
            Client.levelHandler.changeMap(
                new Map(map.getMap(), Path.convert(map.getMap())),
                false, false);
            if (map.getMap().endsWith("/lobby.map")) {
              Client.levelHandler.getPlayers().values().forEach(player -> player.setScore(0));
            }
            break;

          case 7:
            PacketGameState gameState = new PacketGameState(message);
            HashMap<UUID, String> data = gameState.getGameObjects();
            data.forEach((key, value) -> {
              if (!value.split(";")[1].equals("Fist")
                  && !value.split(";")[1].equals("WeaponSpawner")) {
                GameObject gameObject = Client.levelHandler.getGameObjects().get(key);
                if (gameObject == null) {
                  PacketReSend reSend = new PacketReSend(key);
                  Client.connectionHandler.send(reSend.getString());
                } else {
                  if (gameObject instanceof Player player) {
                    player.setLastInputCount(Integer.parseInt(value.split(";")[6]));
                  }
                  if (gameObject instanceof Player player && player == Client.levelHandler.getClientPlayer()) {
                    String[] parts = value.split(";");
                    player.setX(Double.parseDouble(parts[2]));
                    player.setY(Double.parseDouble(parts[3]));
                  } else if (!entity_interpolation || gameObject.getUUID().equals(Client.levelHandler
                      .getClientPlayer().getUUID())) {
                    gameObject.setState(value, setStateSnap);
                  } else {
                    Timestamp now = new Timestamp(System.currentTimeMillis());
                    String[] unpackedData = value.split(";");
                    Vector2 statePos = new Vector2(Double.parseDouble(unpackedData[2]),
                        Double.parseDouble(unpackedData[3]));
                    ArrayList<TimePosition> buffer = gameObject.getPositionBuffer();
                    if (buffer != null) {
                      if (buffer.size() == 8) {
                        buffer.remove(0);
                      }
                      buffer.add(new TimePosition(now, statePos));
                    }
                  }
                }
              }
            });
            if (reconciliation) {
              serverReconciliation(Client.levelHandler.getClientPlayer().getLastInputCount());
            }
            break;
          case 10:
            PacketAward packetAward = new PacketAward(message);
            if(packetAward.getPlayerUUID().equals(Client.levelHandler.getClientPlayer().getUUID())) {
              switch (packetAward.getAwardID()) {
                case 0 :
                  Client.settings.getData().awardAchievement(packetAward.getAwardValue());
                  break;
                case 1:
                  Client.settings.getData().addMoney(packetAward.getAwardValue());
                  break;
              }
            }
          default:
        }
      } catch (IllegalArgumentException | IndexOutOfBoundsException ignored) {
      }
  }


  /**
   * Create game objects sent by the server
   *
   * @param data Data to convert to game objects
   */
  public static void createGameObjects(byte[] data) {
    ObjectInputStream objectInputStream = null;
    try {
      ByteArrayInputStream byteArrayInputStream = new ByteArrayInputStream(data);
      objectInputStream = new ObjectInputStream(byteArrayInputStream);
      ArrayList<GameObject> gameObjects = (ArrayList<GameObject>) objectInputStream
          .readObject();
      gameObjects.forEach(
          gameObject -> Client.levelHandler.getToCreate().put(gameObject.getUUID(), gameObject));
    } catch (IOException e) {
    } catch (ClassNotFoundException e) {
    } finally {
      try {
        if (objectInputStream != null) {
          objectInputStream.close();
        }
      } catch (Exception e) {
      }
    }
  }

  /**
   * Sends the player input to the server
   */
  public static void sendInput() {
    Player player = Client.levelHandler.getClientPlayer();
    PacketInput input =
        new PacketInput(
            player.mouseX,
            player.mouseY,
            player.leftKey,
            player.rightKey,
            player.jumpKey,
            player.click,
            player.throwHoldingKey,
            player.getUUID(),
            Client.inputSequenceNumber);
    Client.connectionHandler.send(input.getString());
    input.setInputSequenceNumber(Client.inputSequenceNumber);
    Client.pendingInputs.add(input);
    Client.inputSequenceNumber++;
  }

  /**
   * Update the client world from based on packets from server
   */
  public static void update() {
    if (prediction) {
      Client.levelHandler.getClientPlayer().update();
    }
    Client.levelHandler.getPlayers().forEach((key, player) -> {
      player.updateNetworkPresentation();
      player.getChildren().forEach(child -> {
        child.update();
        if (child instanceof Arm) {
          child.getChildren().forEach(childChild -> childChild.update());
        }
      });
    });

    //Interpolate Networked Entities
    if (Client.multiplayer && entity_interpolation) {
      interpolateEntities();
    }
  }

}
