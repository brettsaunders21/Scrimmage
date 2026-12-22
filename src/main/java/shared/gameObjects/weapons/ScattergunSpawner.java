package shared.gameObjects.weapons;

import java.util.UUID;
import shared.gameObjects.GameObject;
import shared.gameObjects.Utils.ObjectType;

public class ScattergunSpawner extends GameObject {

  private static final int INTERVAL = 480;
  private int ticksRemaining;
  private UUID lastDrop;

  public ScattergunSpawner(double x, double y, UUID id) {
    super(x, y, 40, 40, ObjectType.WeaponSpawner, id);
  }

  @Override
  public void initialiseAnimation() {
    animation.supplyAnimation("default", "images/empty.png");
  }

  @Override
  public void update() {
    if (ticksRemaining > 0) {
      ticksRemaining--;
      return;
    }
    var objects = settings.getLevelHandler().getGameObjects();
    if (lastDrop != null && objects.get(lastDrop) instanceof Scattergun gun && gun.getHolder() == null) {
      return;
    }
    lastDrop = UUID.randomUUID();
    settings.getLevelHandler().addGameObject(new Scattergun(getX(), getY(), null, lastDrop));
    ticksRemaining = INTERVAL;
  }
}
