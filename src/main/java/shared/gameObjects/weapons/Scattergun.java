package shared.gameObjects.weapons;

import client.handlers.audioHandler.AudioHandler;
import client.main.Client;
import java.util.UUID;
import shared.gameObjects.components.ComponentType;
import shared.gameObjects.components.Rigidbody;
import shared.gameObjects.players.Player;
import shared.util.maths.Vector2;

public class Scattergun extends Handgun {

  static final int PELLETS = 5;
  private static final int SHELLS = 6;
  private static final double SPREAD_STEP = Math.toRadians(8);

  public Scattergun(double x, double y, Player holder, UUID id) {
    super(x, y, "Scattergun", holder, id);
    maxAmmo = SHELLS;
    setAmmo(SHELLS);
    setFireRate(32);
  }

  public Scattergun(Scattergun other) {
    this(other.getX(), other.getY(), other.holder, UUID.randomUUID());
  }

  @Override
  public void initialiseAnimation() {
    animation.supplyAnimation("default", "images/weapons/scattergun.png");
  }

  @Override
  public void fire(double mouseX, double mouseY) {
    if (holder == null || !canFire() || ammo == 0) {
      return;
    }
    updateHolderHandPos();
    double x = holderHandPos[0];
    double y = holderHandPos[1];
    double angle = Math.atan2(mouseY - y, mouseX - x);
    for (int i = 0; i < PELLETS; i++) {
      double aim = angle + (i - PELLETS / 2) * SPREAD_STEP;
      double dx = Math.cos(aim);
      double dy = Math.sin(aim);
      settings.getLevelHandler().addGameObject(new ScatterPellet(
          x + 18 * dx, y + 18 * dy, x + 400 * dx, y + 400 * dy, holder, UUID.randomUUID()));
    }
    Rigidbody body = (Rigidbody) holder.getComponent(ComponentType.RIGIDBODY);
    body.setVelocity(body.getVelocity().sub(new Vector2(310 * Math.cos(angle), 145 * Math.sin(angle))));
    currentCooldown = getDefaultCoolDown();
    deductAmmo();
    new AudioHandler(settings, Client.musicActive).playSFX("MACHINEGUN");
  }
}
