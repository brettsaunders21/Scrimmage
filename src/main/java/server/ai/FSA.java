package server.ai;

import shared.gameObjects.components.ComponentType;
import shared.gameObjects.components.Rigidbody;
import shared.gameObjects.players.Player;
import shared.gameObjects.weapons.Melee;
import shared.gameObjects.weapons.Weapon;
import shared.physics.Physics;
import shared.physics.data.Collision;
import shared.physics.types.RigidbodyType;
import shared.util.maths.Vector2;

/**
 * The finite state automata governing bot behaviour.
 *
 * @author Harry Levick (hxl799)
 */
public enum FSA {
  /**
   * The attacking state
   */
  ATTACKING() {
    public FSA next(Player targetPlayer, Player bot, double targetDistance, int prevHealth) {
      if (targetPlayer == null) {
        return IDLE;
      }
      if (!hasUsableWeapon(bot)) {
        return CHASING;
      }
      if (prevHealth > bot.getHealth() && bot.getHealth() < LOW_HEALTH) {
        return FLEEING;
      }
      if (targetDistance <= weaponRange(bot) && inSight(targetPlayer, bot)) {
        return ATTACKING;
      }
      return CHASING;
    }
  },
  /**
   * The chasing state
   */
  CHASING() {
    public FSA next(Player targetPlayer, Player bot, double targetDistance, int prevHealth) {
      if (targetPlayer == null) {
        return IDLE;
      }
      if (hasUsableWeapon(bot) && targetDistance <= weaponRange(bot) && inSight(targetPlayer, bot)) {
        return ATTACKING;
      }
      if (prevHealth > bot.getHealth() && bot.getHealth() < LOW_HEALTH) {
        return FLEEING;
      }
      return CHASING;
    }
  },
  /**
   * The fleeing state
   */
  FLEEING() {
    public FSA next(Player targetPlayer, Player bot, double targetDistance, int prevHealth) {
      if (targetPlayer == null) {
        return IDLE;
      }

      if (targetDistance > FLEE_BREAK_DISTANCE || !inSight(targetPlayer, bot)) {
        return CHASING;
      }
      return FLEEING;
    }
  },
  /**
   * The idle state
   */
  IDLE() {
    public FSA next(Player targetPlayer, Player bot, double targetDistance, int prevHealth) {
      if (targetPlayer == null) {
        return IDLE;
      }
      if (hasUsableWeapon(bot) && targetDistance <= weaponRange(bot) && inSight(targetPlayer, bot)) {
        return ATTACKING;
      }
      if (bot.getHealth() < LOW_HEALTH && targetDistance < FLEE_BREAK_DISTANCE
          && inSight(targetPlayer, bot)) {
        return FLEEING;
      }
      return CHASING;
    }
  },
  /**
   * The initial state
   */
  INITIAL_STATE() {
    public FSA next(Player targetPlayer, Player bot, double targetDistance, int prevHealth) {
      return FSA.IDLE;
    }
  };

  private static final int LOW_HEALTH = 70;
  private static final double GUN_ENGAGEMENT_RANGE = 620;
  private static final double FLEE_BREAK_DISTANCE = 430;

  /**
   * Determines the state to update to.
   *
   * @param targetPlayer The bots target.
   * @param bot The bot that this FSA is associated with.
   * @param targetDistance The distance to the target.
   * @return The state that we should update to.
   */
  public abstract FSA next(Player targetPlayer, Player bot, double targetDistance, int prevHealth);

  private static boolean hasUsableWeapon(Player bot) {
    Weapon holding = bot.getHolding();
    return holding != null && (holding.isMelee() || (holding.isGun() && holding.getAmmo() != 0));
  }

  private static double weaponRange(Player bot) {
    Weapon holding = bot.getHolding();
    if (holding == null) {
      return 0;
    }
    if (holding.isGun()) {
      return GUN_ENGAGEMENT_RANGE;
    }
    return ((Melee) holding).getRange() + 15;
  }

  private static boolean inSight(Player targetPlayer, Player bot) {
    Vector2 botPosCenter = bot.getTransform().getPos()
        .add(bot.getTransform().getSize().mult(0.5f));
    Vector2 enemyPosCenter = targetPlayer.getTransform().getPos()
        .add(targetPlayer.getTransform().getSize().mult(0.5f));

    Collision rayCast = Physics.raycastAi(botPosCenter,
        enemyPosCenter.sub(botPosCenter),
        null,
        (Bot) bot,
        false);

    if (rayCast == null || rayCast.getCollidedObject() == targetPlayer) {
      return true;
    }

    Rigidbody rigidbody = (Rigidbody) rayCast.getCollidedObject()
        .getComponent(ComponentType.RIGIDBODY);
    return rigidbody == null || rigidbody.getBodyType() != RigidbodyType.STATIC;
  }
}
