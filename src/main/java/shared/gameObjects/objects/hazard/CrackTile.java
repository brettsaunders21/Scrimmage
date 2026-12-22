package shared.gameObjects.objects.hazard;

import java.util.UUID;
import shared.physics.data.Collision;

public class CrackTile extends ArenaHazard {

  static final int WARNING_TICKS = 45;
  private int ticksRemaining;

  public CrackTile(double x, double y, double width, double height, UUID id) {
    super(x, y, width, height, id);
  }

  @Override
  public void initialiseAnimation() {
    animation.supplyAnimation("default", "images/objects/arena/crack-tile.png");
    animation.supplyAnimation("WARNING", "images/objects/arena/crack-tile-warning.png");
  }

  @Override
  public void OnCollisionStay(Collision collision) {
    if (getPhase() == Phase.IDLE && isStandingPlayer(collision)) {
      ticksRemaining = WARNING_TICKS;
      transitionTo(Phase.WARNING);
    }
  }

  @Override
  public void update() {
    super.update();
    if (getPhase() == Phase.WARNING && --ticksRemaining == 0) {
      settings.getLevelHandler().removeGameObject(this);
    }
  }
}
