package shared.gameObjects.objects.hazard;

import java.util.UUID;
import shared.gameObjects.players.Player;
import shared.physics.data.Collision;

public class HotGrate extends ArenaHazard {

  static final int IDLE_TICKS = 180;
  static final int WARNING_TICKS = 60;
  static final int ACTIVE_TICKS = 90;
  static final int DAMAGE_INTERVAL = 30;
  private int ticksRemaining = IDLE_TICKS;

  public HotGrate(double x, double y, double width, double height, UUID id) {
    super(x, y, width, height, id);
  }

  @Override
  public void initialiseAnimation() {
    animation.supplyAnimation("default", "images/objects/arena/hot-grate.png");
    animation.supplyAnimation("WARNING", "images/objects/arena/hot-grate-warning.png");
    animation.supplyAnimation("ACTIVE", "images/objects/arena/hot-grate-active.png");
  }

  @Override
  public void update() {
    super.update();
    if (--ticksRemaining != 0) {
      return;
    }
    switch (getPhase()) {
      case IDLE -> advance(Phase.WARNING, WARNING_TICKS);
      case WARNING -> advance(Phase.ACTIVE, ACTIVE_TICKS);
      case ACTIVE -> advance(Phase.IDLE, IDLE_TICKS);
    }
  }

  private void advance(Phase phase, int duration) {
    ticksRemaining = duration;
    transitionTo(phase);
  }

  @Override
  public void OnCollisionStay(Collision collision) {
    if (getPhase() == Phase.ACTIVE && ticksRemaining % DAMAGE_INTERVAL == 0
        && isStandingPlayer(collision)) {
      ((Player) collision.getCollidedObject()).deductHp(12, this);
    }
  }
}
