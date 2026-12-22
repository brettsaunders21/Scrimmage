package shared.handlers.levelHandler;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import client.main.Settings;
import java.io.File;
import org.junit.Test;
import shared.gameObjects.MapDataObject;
import shared.gameObjects.components.Collider;
import shared.gameObjects.components.ComponentType;
import shared.gameObjects.components.Rigidbody;
import shared.physics.types.RigidbodyType;
import shared.util.maths.Vector2;

public class NamedArenaTest {

  @Test
  public void namedArenasHaveSixSupportedSpawns() {
    Settings settings = new Settings(null, null);
    for (Map map : LevelHandler.loadPlaylist(new File(settings.getMapsPath(), "playlist1"))) {
      if (map.getName().matches("map[0-9]+")) {
        continue;
      }
      var objects = MapLoader.loadMap(map.getPath()).values();
      MapDataObject data = objects.stream().filter(MapDataObject.class::isInstance)
          .map(MapDataObject.class::cast).findFirst().orElseThrow();
      assertEquals(GameState.IN_GAME, data.getGameState());
      assertNotNull(data.getBackground());
      assertEquals(6, data.getSpawnPoints().stream()
          .map(spawn -> spawn.getX() + "," + spawn.getY()).distinct().count());
      for (Vector2 spawn : data.getSpawnPoints()) {
        assertTrue(map.getName() + " spawn outside arena", spawn.getX() >= 0
            && spawn.getX() + 80 <= settings.getMapWidth() && spawn.getY() >= 0);
        assertTrue(map.getName() + " spawn overlaps a collider: " + spawn, objects.stream()
            .filter(object -> object.getComponent(ComponentType.COLLIDER) instanceof Collider collider
                && !collider.isTrigger())
            .noneMatch(object -> object.getX() < spawn.getX() + 80
                && object.getX() + object.getTransform().getSize().getX() > spawn.getX()
                && object.getY() < spawn.getY() + 110
                && object.getY() + object.getTransform().getSize().getY() > spawn.getY()));
        assertTrue(map.getName() + " spawn has no nearby ground: " + spawn, objects.stream()
            .anyMatch(object -> object.getComponent(ComponentType.RIGIDBODY) instanceof Rigidbody body
                && body.getBodyType() == RigidbodyType.STATIC
                && spawn.getX() + 40 >= object.getX()
                && spawn.getX() + 40 <= object.getX() + object.getTransform().getSize().getX()
                && object.getY() >= spawn.getY() + 110 && object.getY() <= spawn.getY() + 170));
      }
    }
  }
}
