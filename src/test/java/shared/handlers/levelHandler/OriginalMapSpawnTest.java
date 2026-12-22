package shared.handlers.levelHandler;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import client.main.Settings;
import java.io.File;
import java.util.List;
import org.junit.Test;
import shared.gameObjects.GameObject;
import shared.gameObjects.MapDataObject;
import shared.gameObjects.components.Collider;
import shared.gameObjects.components.ComponentType;
import shared.gameObjects.components.Rigidbody;
import shared.gameObjects.weapons.WeaponSpawner;
import shared.physics.types.RigidbodyType;
import shared.util.maths.Vector2;

public class OriginalMapSpawnTest {

  @Test
  public void originalArenasHaveClearSpawnsAndWeaponDropsAboveSolidGround() {
    Settings settings = new Settings(null, null);
    File playlist = new File(settings.getMapsPath(), "playlist1");
    for (int i = 1; i <= 10; i++) {
      String name = "map" + i;
      var objects = MapLoader.loadMap(new File(playlist, name + ".map").getPath()).values();
      MapDataObject data = objects.stream().filter(MapDataObject.class::isInstance)
          .map(MapDataObject.class::cast).findFirst().orElseThrow();
      List<GameObject> solids = objects.stream().filter(
          object -> object.getComponent(ComponentType.COLLIDER) instanceof Collider collider
              && !collider.isTrigger()).toList();
      List<WeaponSpawner> drops = objects.stream().filter(WeaponSpawner.class::isInstance)
          .map(WeaponSpawner.class::cast).toList();
      assertEquals(name, 16, data.getSpawnPoints().size());
      assertEquals(name, 16, drops.size());
      for (Vector2 spawn : data.getSpawnPoints()) {
        assertClearLanding(name + " spawn", spawn.getX(), spawn.getY(), 80, 110, settings, solids);
      }
      for (WeaponSpawner drop : drops) {
        assertClearLanding(name + " weapon drop", drop.getX(), drop.getY(),
            drop.getTransform().getSize().getX(), drop.getTransform().getSize().getY(),
            settings, solids);
      }
    }
  }

  private void assertClearLanding(String description, double x, double y, double width,
      double height, Settings settings, List<GameObject> solids) {
    String at = description + " at (" + x + ", " + y + ")";
    assertTrue(at + " is outside the arena", x >= 0 && x + width <= settings.getMapWidth()
        && y >= 0 && y + height <= settings.getMapHeight());
    assertTrue(at + " overlaps terrain", solids.stream().noneMatch(object ->
        x < object.getX() + object.getTransform().getSize().getX() && x + width > object.getX()
            && y < object.getY() + object.getTransform().getSize().getY() && y + height > object.getY()));
    double centerX = x + width / 2;
    assertTrue(at + " has no landing", solids.stream().anyMatch(object ->
        object.getComponent(ComponentType.RIGIDBODY) instanceof Rigidbody body
            && body.getBodyType() == RigidbodyType.STATIC && object.getY() >= y + height
            && centerX >= object.getX()
            && centerX < object.getX() + object.getTransform().getSize().getX()));
  }
}
