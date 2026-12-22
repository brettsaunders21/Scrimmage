package shared.gameObjects.objects.hazard;

import static org.junit.Assert.assertEquals;

import java.util.UUID;
import org.junit.Test;
import shared.gameObjects.components.Collider;
import shared.gameObjects.components.ComponentType;
import shared.gameObjects.players.Player;
import shared.physics.data.Collision;

public class ArenaHazardTest {

  @Test
  public void crackTileWarnsWhenPlayerStandsOnTop() {
    CrackTile tile = new CrackTile(100, 400, 120, 40, UUID.randomUUID()) {
      @Override
      protected void transitionTo(Phase next) {
        applyPhase(next);
      }
    };
    tile.OnCollisionStay(contact(tile, new Player(120, 415, UUID.randomUUID())));
    assertEquals(ArenaHazard.Phase.IDLE, tile.getPhase());
    tile.OnCollisionStay(contact(tile, new Player(120, 291, UUID.randomUUID())));
    assertEquals(ArenaHazard.Phase.WARNING, tile.getPhase());
  }

  @Test
  public void hotGrateWarnsThenDamagesAndCools() {
    HotGrate grate = new HotGrate(100, 400, 120, 40, UUID.randomUUID()) {
      @Override
      protected void transitionTo(Phase next) {
        applyPhase(next);
      }
    };
    Player player = new Player(120, 291, UUID.randomUUID());
    Collision contact = contact(grate, player);
    int startingHealth = player.getHealth();
    tick(grate, HotGrate.IDLE_TICKS);
    assertEquals(ArenaHazard.Phase.WARNING, grate.getPhase());
    grate.OnCollisionStay(contact);
    assertEquals(startingHealth, player.getHealth());
    tick(grate, HotGrate.WARNING_TICKS);
    assertEquals(ArenaHazard.Phase.ACTIVE, grate.getPhase());
    grate.OnCollisionStay(contact);
    assertEquals(startingHealth - 12, player.getHealth());
    tick(grate, HotGrate.ACTIVE_TICKS);
    assertEquals(ArenaHazard.Phase.IDLE, grate.getPhase());
  }

  private Collision contact(ArenaHazard tile, Player player) {
    return new Collision(player, (Collider) tile.getComponent(ComponentType.COLLIDER),
        (Collider) player.getComponent(ComponentType.COLLIDER));
  }

  private void tick(ArenaHazard hazard, int ticks) {
    for (int i = 0; i < ticks; i++) {
      hazard.update();
    }
  }
}
