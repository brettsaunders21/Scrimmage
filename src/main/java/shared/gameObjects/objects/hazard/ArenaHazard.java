package shared.gameObjects.objects.hazard;

import java.util.UUID;
import shared.gameObjects.Blocks.Stone.StoneFloorObject;
import shared.gameObjects.Utils.ObjectType;
import shared.gameObjects.players.Player;
import shared.physics.data.Collision;
import shared.util.maths.Vector2;

public abstract class ArenaHazard extends StoneFloorObject implements Hazard {

  public enum Phase { IDLE, WARNING, ACTIVE }

  private Phase phase = Phase.IDLE;

  protected ArenaHazard(double x, double y, double width, double height, UUID id) {
    super(x, y, width, height, ObjectType.Bot, id);
  }

  public Phase getPhase() {
    return phase;
  }

  protected void transitionTo(Phase next) {
    applyPhase(next);
    settings.getLevelHandler().sendHazardPhase(this);
  }

  public void applyPhase(Phase next) {
    phase = next;
    if (animation != null) {
      animation.switchAnimation(next == Phase.IDLE ? "default" : next.name());
    }
  }

  protected boolean isStandingPlayer(Collision collision) {
    return collision.getCollidedObject() instanceof Player player && player.isActive()
        && Vector2.Up().equals(collision.getNormalCollision());
  }
}
