package shared.gameObjects.weapons;

import java.util.UUID;
import shared.gameObjects.players.Player;

class ScatterPellet extends Bullet {

  private int flightTicks = 10;

  ScatterPellet(double x, double y, double targetX, double targetY, Player holder, UUID id) {
    super(x, y, targetX, targetY, 9, 32, 12, holder, id);
  }

  @Override
  public void initialiseAnimation() {
    animation.supplyAnimation("default", "images/weapons/roundedBullet.png");
  }

  @Override
  public void update() {
    if (--flightTicks == 0) {
      settings.getLevelHandler().removeGameObject(this);
    } else {
      super.update();
    }
  }
}
