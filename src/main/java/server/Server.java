package server;

import client.main.Settings;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectOutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import javafx.animation.AnimationTimer;
import javafx.application.Application;
import javafx.scene.Cursor;
import javafx.scene.Group;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.scene.transform.Scale;
import javafx.stage.Stage;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import shared.gameObjects.GameObject;
import shared.gameObjects.MapDataObject;
import shared.gameObjects.objects.ObjectManager;
import shared.gameObjects.players.Limb;
import shared.gameObjects.players.Player;
import shared.gameObjects.weapons.Punch;
import shared.gameObjects.weapons.Weapon;
import shared.handlers.levelHandler.LevelHandler;
import shared.handlers.levelHandler.Map;
import shared.packets.NetworkProtocol;
import shared.packets.PacketGameState;
import shared.packets.PacketInput;
import shared.packets.PacketJoin;
import shared.packets.PacketMap;
import shared.physics.Physics;
import shared.util.Path;
import shared.util.concurrentlinkedhashmap.ConcurrentLinkedHashMap;
import shared.util.maths.Vector2;

/**
 * The Server Application
 */
public class Server extends Application {

  private static final Logger LOGGER = LogManager.getLogger(Server.class.getName());
  /**
   * The level handler attached to the application
   */
  public static LevelHandler levelHandler;
  /**
   * The settings container attached to the application
   */
  public static Settings settings;
  private static Group gameRoot;
  private final AtomicBoolean sendAllObjects = new AtomicBoolean(false);
  private int counter;
  private final int maxPlayers = 2;
  private final int serverUpdateRate = 3;
  private final String gameTitle = "SERVER";
  /**
   * Current game state of the server
   */
  public ServerState serverState;
  private static final int MATCH_SECONDS = 60;
  private static final int PODIUM_SECONDS = 15;
  private final LinkedHashMap<ServerReceiver, Player> connected = new LinkedHashMap<>();
  private long deadline;
  private long roundRespawn;
  private int mapGeneration;
  private long stateSequence;
  private java.util.Map<UUID, String> combatState = new LinkedHashMap<>();
  private ConcurrentMap<Player, BlockingQueue<PacketInput>> inputQueue;
  private ServerSocket serverSocket = null;
  private final ConcurrentMap<String, UdpSession> udpSessions = new ConcurrentHashMap<>();
  private ExecutorService executor;
  private DatagramSocket socket;
  //Rendering
  private Group root;
  private Group backgroundRoot;
  private Scene scene;
  public static Group overlayRoot;
  private static Group uiRoot;
  private static Group overlayBackground;
  private static Group lightingRoot;

  public static void main(String args[]) {
    launch(args);
  }

  public static LevelHandler getLevelHandler() {
    return levelHandler;
  }

  /**
   * Send data to clients
   *
   * @param buffer Data as a byte array
   * @param object If true, server is sending objects
   */
  public void sendToClients(byte[] buffer, boolean object) {
    String message = object ? "OBJECT," + Base64.getEncoder().encodeToString(buffer)
        : new String(buffer, StandardCharsets.UTF_8);
    connected.keySet().forEach(peer -> peer.send(message));
  }

  //Updates the Physics of the objects on the Server
  private void updateSimulation() {
    /** Check Collisions */
    Physics.gameObjects = levelHandler.getGameObjects();
    inputQueue.forEach(
        ((player, packetInputs) -> {
          PacketInput temp = packetInputs.poll();
          if (temp != null) {
            LOGGER.debug("Input-:" + temp.getString());
            player.click = temp.isClick();
            player.rightKey = temp.isRightKey();
            player.leftKey = temp.isLeftKey();
            player.mouseX = temp.getX();
            player.mouseY = temp.getY();
            player.jumpKey = temp.isJumpKey();
            player.throwHoldingKey = temp.isThrowKey();
            player.setLastInputCount(temp.getInputSequenceNumber());
          }
        }));
    levelHandler.getPlayers().forEach((key, player) -> player.applyInput());

    levelHandler.getGameObjects().forEach((key, gameObject) -> gameObject.updateCollision());
    Physics.clearCollisions();
    /** Update Game Objects */
    levelHandler.getGameObjects().forEach((key, gameObject) -> gameObject.update());
    ObjectManager.update();
  }

  /**
   * Adds new player to input list
   *
   * @param player Player to add
   */
  public void queueInput(Player player, PacketInput input) {
    BlockingQueue<PacketInput> queue = inputQueue.get(player);
    if (queue != null && !queue.offer(input)) {
      queue.poll();
      queue.offer(input);
    }
  }

  private void sendWorldState() {
    ArrayList<GameObject> gameObjectsFiltered = new ArrayList<>();
    for (UUID key : levelHandler.getGameObjects().keySet()) {
      GameObject gameObject = levelHandler.getGameObjects().get(key);
      if (!(gameObject instanceof MapDataObject)) {
        gameObjectsFiltered.add(gameObject);
      }
    }

    PacketGameState gameState = new PacketGameState(gameObjectsFiltered, sendAllObjects.get());
    sendAllObjects.set(false);

    if (gameState.isUpdate()) {
      byte[] buffer = (mapGeneration + "," + stateSequence++ + "," + gameState.getString())
          .getBytes(StandardCharsets.UTF_8);
      if (buffer.length > NetworkProtocol.MAX_DATAGRAM) {
        return;
      }
      long now = System.nanoTime();
      for (ServerReceiver peer : connected.keySet()) {
        InetSocketAddress endpoint = peer.udpSession().endpoint(now);
        if (endpoint == null) {
          continue;
        }
        try {
          socket.send(new DatagramPacket(buffer, buffer.length, endpoint));
        } catch (IOException e) {
          LOGGER.debug("Unable to send world state to " + endpoint, e);
        }
      }
    }
  }

  private void sendCombatState() {
    java.util.Map<UUID, String> nextState = new LinkedHashMap<>();
    levelHandler.getPlayers().values().forEach(player -> nextState.put(player.getUUID(),
        "COMBAT_PLAYER," + player.getUUID() + "," + player.getHealth() + "," + player.isActive()
            + "," + player.getScore() + "," + player.isAimingLeft() + "," + player.mouseX
            + "," + player.mouseY));
    levelHandler.getGameObjects().values().forEach(object -> {
      if (object instanceof Weapon weapon && !(weapon instanceof Punch)) {
        nextState.put(weapon.getUUID(), "COMBAT_WEAPON," + weapon.getUUID() + ","
            + (weapon.getHolder() == null ? "" : weapon.getHolder().getUUID()) + ","
            + weapon.getAmmo());
      }
    });
    nextState.forEach((id, message) -> {
      if (!message.equals(combatState.get(id))) {
        connected.keySet().forEach(peer -> peer.send(message));
      }
    });
    combatState = nextState;
  }

  /**
   * Initializes the Server
   */
  public void init() {
    executor = new ThreadPoolExecutor(0, 16, 30, TimeUnit.SECONDS, new SynchronousQueue<>(),
        task -> {
          Thread thread = new Thread(task, "LAN server receiver");
          thread.setDaemon(true);
          return thread;
        });
    settings = new Settings(levelHandler, gameRoot);
    settings.setLevelHandler(levelHandler);
    inputQueue = new ConcurrentHashMap<>();
    int port = NetworkProtocol.port();
    try {
      this.socket = new DatagramSocket(port);
      this.serverSocket = new ServerSocket(port);
    } catch (IOException e) {
      if (socket != null) {
        socket.close();
      }
      throw new IllegalStateException("Could not open Scrimmage server on TCP and UDP " + port, e);
    }
    serverState = ServerState.WAITING_FOR_PLAYERS;
  }

  private void scaleRendering(Stage primaryStage) {
    Vector2 scaleRatio = new Vector2(scene.getWidth() / settings.getMapWidth(),
        scene.getHeight() / settings.getMapHeight());
    Scale scale = new Scale(scaleRatio.getX(), scaleRatio.getY(), 0, 0);
    primaryStage.getScene().getRoot().getTransforms().setAll(scale);
  }

  private void checkConditions() {
    if (serverState == ServerState.WAITING_FOR_PLAYERS || serverState == ServerState.PODIUM) {
      return;
    }
    ArrayList<Player> alive = new ArrayList<>();
      for (UUID key : levelHandler.getPlayers().keySet()) {
        Player p = levelHandler.getPlayers().get(key);
        if (p.isActive()) {
          alive.add(p);
        }
        if (alive.size() > 1) {
          break;
        }
      }
    if (shouldStartMatch(serverState, alive.size())) {
      startMatch();
    } else if (serverState == ServerState.IN_GAME && alive.size() <= 1) {
      if (roundRespawn == 0) {
        alive.forEach(Player::increaseScore);
        roundRespawn = System.nanoTime() + 1_000_000_000L;
      } else if (System.nanoTime() >= roundRespawn) {
        levelHandler.respawnPlayers();
        roundRespawn = 0;
      }
    } else if (serverState == ServerState.WAITING_FOR_READYUP && alive.isEmpty()) {
      levelHandler.respawnPlayers();
    }
  }

  static boolean shouldStartMatch(ServerState state, int survivors) {
    return state == ServerState.WAITING_FOR_READYUP && survivors == 1;
  }

  /**
   * Begin the timer
   */
  private void startMatch() {
    serverState = ServerState.IN_GAME;
    changeMap(levelHandler.pollPlayList(), MATCH_SECONDS);
  }

  private void returnToLobby() {
    serverState = connected.size() == maxPlayers ? ServerState.WAITING_FOR_READYUP
        : ServerState.WAITING_FOR_PLAYERS;
    levelHandler.getPlayers().values().forEach(player -> player.setScore(0));
    changeMap(menuMap("lobby"), 0);
  }

  private static Map menuMap(String name) {
    String path = "menus/" + name + ".map";
    return new Map(path, Path.convert("src/main/resources/" + path));
  }

  private PacketMap mapPacket(Map map, int seconds) {
    String relative = Paths.get(Path.getResourcesPath()).relativize(Paths.get(map.getPath()))
        .toString().replace('\\', '/');
    return new PacketMap("src/main/resources/" + relative, mapGeneration, seconds);
  }

  private void changeMap(Map map, int seconds) {
    mapGeneration++;
    roundRespawn = 0;
    combatState.clear();
    if (serverState == ServerState.PODIUM) {
      levelHandler.getPlayers().values().forEach(player ->
          sendToClients(("SCORE," + player.getUUID() + "," + player.getScore())
              .getBytes(StandardCharsets.UTF_8), false));
    }
    inputQueue.values().forEach(BlockingQueue::clear);
    sendToClients(mapPacket(map, seconds).getData(), false);
    levelHandler.changeMap(map, true, true);
    sendAllObjects.set(true);
    deadline = seconds == 0 ? 0 : System.nanoTime() + seconds * 1_000_000_000L;
  }

  @Override
  public void start(Stage primaryStage) {
    setupRender(primaryStage);
    levelHandler = new LevelHandler(settings, backgroundRoot, gameRoot, this);
    settings.setLevelHandler(levelHandler);
    settings.setGameRoot(gameRoot);
    executor.execute(this::receiveUdpHellos);
    executor.execute(() -> {
      while (!serverSocket.isClosed()) {
        try {
          Socket peer = serverSocket.accept();
          ServerReceiver receiver = new ServerReceiver(this, peer);
          try {
            executor.execute(receiver);
          } catch (RejectedExecutionException e) {
            receiver.close();
          }
        } catch (IOException e) {
          if (!serverSocket.isClosed()) {
            LOGGER.warn("Unable to accept LAN connection", e);
          }
        }
      }
    });

    Physics.settings = settings;

    new AnimationTimer() {

      @Override
      public void handle(long now) {
        counter++;
        if (deadline != 0 && System.nanoTime() >= deadline) {
          if (serverState == ServerState.IN_GAME) {
            serverState = ServerState.PODIUM;
            changeMap(menuMap("score"), PODIUM_SECONDS);
          } else if (serverState == ServerState.PODIUM) {
            returnToLobby();
          }
        }

        /** Process Update */
        if (serverState != ServerState.PODIUM) {
          updateSimulation();
          if (!connected.isEmpty()) {
            sendCombatState();
          }
        }
        checkConditions();

        scaleRendering(primaryStage);

        /** Render Game Objects */
        levelHandler.getGameObjects().forEach((key, gameObject) -> gameObject.render());
        if (levelHandler.getBackground() != null) {
          levelHandler.getBackground().render();
        }

        /** Send update to all clients */
        if (!connected.isEmpty() && counter >= serverUpdateRate) {
          counter = 0;
          sendWorldState();
        }
      }
    }.start();
  }

  private void receiveUdpHellos() {
    byte[] buffer = new byte[NetworkProtocol.UDP_HELLO_LENGTH + 1];
    while (!socket.isClosed()) {
      DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
      try {
        socket.receive(packet);
        if (packet.getLength() != NetworkProtocol.UDP_HELLO_LENGTH) {
          continue;
        }
        String hello = new String(buffer, 0, packet.getLength(), StandardCharsets.US_ASCII);
        if (!hello.startsWith(NetworkProtocol.UDP_PREFIX)) {
          continue;
        }
        UdpSession session = udpSessions.get(hello.substring(NetworkProtocol.UDP_PREFIX.length()));
        if (session != null && session.refresh((InetSocketAddress) packet.getSocketAddress(),
            System.nanoTime())) {
          socket.send(packet);
        }
      } catch (IOException e) {
        if (!socket.isClosed()) {
          LOGGER.debug("Unable to receive UDP hello", e);
        }
      }
    }
  }

  /**
   * Sends a list of updated objects to all the clients
   *
   * @param gameobjects List of objects to send
   */
  public void sendObjects(ConcurrentLinkedHashMap<UUID, GameObject> gameobjects) {
    if (connected.isEmpty()) {
      return;
    }
    for (GameObject object : new ArrayList<>(gameobjects.values())) {
      byte[] data = serializeObject(object);
      if (data != null) {
        sendToClients(data, true);
      }
    }
  }

  private byte[] serializeObject(GameObject object) {
    if (object instanceof Limb || object instanceof Punch) {
      return null;
    }
    if (!javafx.application.Platform.isFxApplicationThread()) {
      throw new IllegalStateException("World snapshots must be captured on the simulation thread");
    }
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    try (ObjectOutputStream output = new ObjectOutputStream(bytes)) {
      ArrayList<GameObject> objects = new ArrayList<>();
      objects.add(object);
      output.writeObject(objects);
      output.flush();
      return bytes.toByteArray();
    } catch (IOException e) {
      LOGGER.warn("Unable to send object " + object.getUUID(), e);
      return null;
    }
  }

  void resendObject(ServerReceiver peer, UUID id) {
    GameObject object = levelHandler.getGameObjects().get(id);
    if (connected.containsKey(peer) && object != null) {
      byte[] data = serializeObject(object);
      if (data != null) {
        peer.send("OBJECT," + Base64.getEncoder().encodeToString(data));
      }
    }
  }

  /**
   * Adds a player to the server and renders them
   *
   * @param joinPacket Packet of data responsible for join details
   * @param peer connection for the player
   * @return The player object
   */
  public Player addPlayer(PacketJoin joinPacket, ServerReceiver peer) {
    if (connected.size() >= maxPlayers || serverState != ServerState.WAITING_FOR_PLAYERS
        || ServerReceiver.objectIds(joinPacket).stream()
            .anyMatch(levelHandler.getGameObjects()::containsKey)) {
      return null;
    }
    Player player = new Player(joinPacket.getX(), joinPacket.getY(), joinPacket.getClientID());
    player.initialise(gameRoot, settings, joinPacket.getLegLeftUUID(), joinPacket.getLegRightUUID(),
        joinPacket.getBodyUUID(), joinPacket.getHeadUUID(), joinPacket.getArmLeftUUID(),
        joinPacket.getArmRightUUID(), joinPacket.getHandLeftUUID(), joinPacket.getHandRightUUID());
    player.setUsername(joinPacket.getUsername());
    levelHandler.addPlayer(player, joinPacket.getPlayerSkin());
    UdpSession session = peer.udpSession();
    udpSessions.put(session.token(), session);
    peer.send("JOINED," + session.token());
    peer.send(mapPacket(levelHandler.getMap(), 0).getString());
    connected.put(peer, player);
    inputQueue.put(player, new ArrayBlockingQueue<>(120));
    levelHandler.getPlayers().keySet().forEach(id -> resendObject(peer, id));
    levelHandler.getGameObjects().values().forEach(object -> {
      if (object instanceof Weapon) {
        resendObject(peer, object.getUUID());
      }
    });
    combatState.values().forEach(peer::send);
    if (connected.size() == maxPlayers) {
      serverState = ServerState.WAITING_FOR_READYUP;
    }
    return player;
  }

  void removePlayer(ServerReceiver peer) {
    udpSessions.remove(peer.udpSession().token());
    Player player = connected.remove(peer);
    if (player != null) {
      inputQueue.remove(player);
      sendToClients(("PLAYER_LEFT," + player.getUUID()).getBytes(StandardCharsets.UTF_8), false);
      levelHandler.removePlayer(player);
      if (serverState != ServerState.PODIUM) {
        returnToLobby();
      }
    }
  }

  @Override
  public void stop() throws IOException {
    serverSocket.close();
    socket.close();
    connected.keySet().forEach(ServerReceiver::close);
    executor.shutdownNow();
  }

  private String lanAddresses() {
    try {
      return NetworkInterface.networkInterfaces()
          .filter(network -> !network.isVirtual())
          .flatMap(NetworkInterface::inetAddresses)
          .filter(address -> address instanceof Inet4Address && !address.isLoopbackAddress())
          .map(InetAddress::getHostAddress)
          .collect(java.util.stream.Collectors.joining(", "));
    } catch (IOException e) {
      return "";
    }
  }

  /**
   * Initialises the rendering stage of the game setup
   *
   * @param primaryStage The JavaFX stage the game elements are to be placed into
   */
  private void setupRender(Stage primaryStage) {
    root = new Group();
    backgroundRoot = new Group();
    gameRoot = new Group();
    lightingRoot = new Group();
    uiRoot = new Group();
    overlayRoot = new Group();
    overlayBackground = new Group();

    root.setStyle("-fx-font-family: Kenney Future");

    root.getChildren().add(backgroundRoot);
    root.getChildren().add(gameRoot);
    root.getChildren().add(lightingRoot);
    root.getChildren().add(uiRoot);
    root.getChildren().add(overlayBackground);
    root.getChildren().add(overlayRoot);
    settings.setOverlay(overlayRoot);

    String addresses = lanAddresses();
    primaryStage.setTitle(gameTitle + " — LAN: " + (addresses.isEmpty() ? "no host IP found" : addresses));
    primaryStage.getIcons().add(new Image("images/logo.png"));

    scene = new Scene(root, settings.getWindowWidth(), settings.getWindowHeight());
    scene.setCursor(Cursor.CROSSHAIR);
    scene.getStylesheets().add("style.css");

    primaryStage.setScene(scene);
    primaryStage.setFullScreen(false);
    primaryStage.show();
  }
}
