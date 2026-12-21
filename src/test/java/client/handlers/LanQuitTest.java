package client.handlers;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import client.handlers.networkHandlers.ConnectionHandler;
import client.main.Client;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.junit.Test;
import shared.gameObjects.components.ComponentType;
import shared.gameObjects.components.Rigidbody;
import shared.gameObjects.menu.main.ButtonMultiplayer;
import shared.gameObjects.players.Player;
import shared.handlers.levelHandler.GameState;
import shared.handlers.levelHandler.Map;
import shared.util.Path;
import shared.util.maths.Vector2;

public class LanQuitTest {

  @Test
  public void quittingWhileFallingKeepsMultiplayerJoinUsable() throws Exception {
    assumeTrue(Boolean.getBoolean("scrimmage.test.javafx"));
    FutureTask<Void> result = new FutureTask<>(() -> {
      Player player = Client.levelHandler.getClientPlayer();
      assertEquals(GameState.MULTIPLAYER, Client.levelHandler.getGameState());
      assertTrue(Client.gameRoot.getChildren().stream().anyMatch(TextField.class::isInstance));
      assertTrue("Death overlay returned after switching to Multiplayer",
          Client.overlayRoot.getChildren().isEmpty());
      assertTrue(player.isActive());
      return null;
    });
    FutureTask<Void> start = new FutureTask<>(() -> {
      Client client = new Client();
      client.init();
      Client.musicActive = false;
      client.start(new Stage());
      Client.levelHandler.changeMap(new Map("Arena",
          Path.convert("src/main/resources/maps/playlist1/map2.map")), true, false);
      Player player = Client.levelHandler.getClientPlayer();
      Client.connectionHandler = new ConnectionHandler("localhost");
      Client.multiplayer = true;
      Client.settings.setMultiplayer(true);
      Client.timeRemaining = 17;
      Client.inputSequenceNumber = 26;
      player.setLastInputCount(25);
      player.leftKey = true;
      player.applyCombatState(0, false, 3, false, 0, 0);
      player.updateNetworkPresentation();
      assertFalse(Client.overlayRoot.getChildren().isEmpty());
      Rigidbody body = (Rigidbody) player.getComponent(ComponentType.RIGIDBODY);
      body.setVelocity(new Vector2(0, 100000));

      Client.settingsToggle();
      Button quit = Client.overlayRoot.getChildren().stream()
          .filter(Button.class::isInstance).map(Button.class::cast)
          .filter(button -> button.getText().equals("QUIT")).findFirst().orElseThrow();
      quit.getOnMousePressed().handle(null);
      assertNull(Client.connectionHandler);
      assertEquals(GameState.MAIN_MENU, Client.levelHandler.getGameState());
      assertTrue(Client.overlayRoot.getChildren().isEmpty());
      assertEquals(0, Client.timeRemaining);
      assertEquals(0, Client.inputSequenceNumber);
      assertEquals(0, player.getLastInputCount());
      assertEquals(0, player.getScore());
      assertFalse(player.leftKey);
      assertEquals(0, body.getVelocity().getY(), 0);
      ButtonMultiplayer multiplayer = Client.levelHandler.getGameObjects().values().stream()
          .filter(ButtonMultiplayer.class::isInstance).map(ButtonMultiplayer.class::cast)
          .findFirst().orElseThrow();
      multiplayer.doOnClick(null);
      PauseTransition settle = new PauseTransition(Duration.seconds(1));
      settle.setOnFinished(event -> result.run());
      settle.play();
      return null;
    });
    Platform.startup(start);
    try {
      start.get(15, TimeUnit.SECONDS);
      result.get(15, TimeUnit.SECONDS);
    } finally {
      Platform.exit();
    }
  }
}
