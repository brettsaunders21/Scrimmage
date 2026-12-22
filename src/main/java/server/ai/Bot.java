package server.ai;

import client.handlers.accountHandler.AccountData;
import client.main.Settings;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.stream.Collectors;
import javafx.scene.Group;
import shared.gameObjects.players.Player;
import shared.gameObjects.weapons.Weapon;
import shared.handlers.levelHandler.LevelHandler;
import shared.util.maths.Vector2;

/**
 * @author Harry Levick (hxl799)
 */
public class Bot extends Player {

  /**
   * The action array index for jump key
   */
  public transient static final int KEY_JUMP = 0;
  /**
   * The action array index for left key
   */
  public transient static final int KEY_LEFT = 1;
  /**
   * The action array index for right key
   */
  public transient static final int KEY_RIGHT = 2;
  /**
   * The bots target
   */
  public transient Player targetPlayer;
  /**
   * The state that the bot is in
   */
  FSA state;
  /**
   * All of the players in the world, players + bots
   */
  transient LinkedHashMap<UUID, Player> allPlayers;
  /**
   * The levelHandler passed in the constructor, used for collecting game objects
   */
  transient LevelHandler levelHandler;
  /**
   * Thread to govern the chasing path to the enemy
   */
  transient ChasingThread chasingThread;
  /**
   * Thread to govern the fleeing path from the enemy
   */
  transient FleeingThread fleeingThread;
  /**
   * The list of actions to take from when the bot is chasing the enemy
   */
  transient List<boolean[]> chasingPlan;
  /**
   * The list of actions to take from when the bot is fleeing the enemy
   */
  transient List<boolean[]> fleeingPlan;

  transient int prevHealth;

  private static final int TARGET_COMMIT_TICKS = 100;
  private static final int AIM_UPDATE_TICKS = 7;
  private static final int STUCK_TICKS = 26;
  private static final int RECOVERY_TICKS = 13;

  private transient Random random = new Random();
  private transient Player committedTarget;
  private transient int targetTicks;
  private transient double aimOffsetX;
  private transient double aimOffsetY;
  private transient int aimTicks;
  private transient int reactionTicks;
  private transient int burstTicks;
  private transient int pauseTicks;
  private transient double lastX;
  private transient double lastY;
  private transient int stuckTicks;
  private transient int recoveryTicks;
  private transient boolean recoveryLeft;
  private transient int strafeTicks;
  private transient boolean strafeLeft;
  private transient boolean[] activePlanAction;
  private transient int actionRepeatTicks;

  /**
   * @param x x pos of the bot
   * @param y y pos of the bot
   */
  public Bot(double x, double y, UUID playerUUID, LevelHandler levelHandler) {
    super(x, y, playerUUID);
    this.prevHealth = this.health;
    this.state = FSA.INITIAL_STATE;
    this.levelHandler = levelHandler;
    this.targetPlayer = findTarget();
    this.chasingPlan = Collections.synchronizedList(new ArrayList<>());
    this.fleeingPlan = Collections.synchronizedList(new ArrayList<>());

    this.chasingThread = new ChasingThread(this, chasingPlan);
    this.fleeingThread = new FleeingThread(this, fleeingPlan);
    this.lastX = x;
    this.lastY = y;
    this.reactionTicks = 8 + random.nextInt(10);
  }

  /**
   * Constructor to copy an object of Bot.
   *
   * @param that object to be copied
   */
  public Bot(Bot that) {
    super(that.getX(), that.getY(), UUID.randomUUID());
    this.levelHandler = that.levelHandler;
    this.random = new Random();
    this.lastX = that.getX();
    this.lastY = that.getY();
  }

  /**
   * Begins the loops of both the chasing path-finder thread and the fleeing path-finder thread.
   */
  public void startThread() {
    chasingThread.start();
    fleeingThread.start();
  }

  /**
   * Terminates the bot's threads and creates new ones, used when the map is changed.
   */
  public void reset() {
    terminate();
    super.reset();

    chasingThread = new ChasingThread(this, chasingPlan);
    fleeingThread = new FleeingThread(this, fleeingPlan);
    startThread();
  }

  /**
   * Terminate all threads and clear the paths so that the bot stops moving immediately
   */
  public void terminate() {
    chasingThread.terminate();
    fleeingThread.terminate();
    chasingPlan.clear();
    fleeingPlan.clear();
  }

  /**
   * Check to see if the bot can jump in its current position
   *
   * @return True if the bot is on the ground (can jump).
   */
  public boolean mayJump() {
    return grounded;
  }

  @Override
  public void update() {

    if (!active) {
      chasingThread.terminate();
      fleeingThread.terminate();
    }
    setFalse();

    double distanceToTarget = 0;
    targetPlayer = findTarget();

    if (targetPlayer != null) {
      distanceToTarget = calcDist();
    }

    Weapon nearbyWeapon = findClosestItem(levelHandler.getGameObjects().values().stream()
        .filter(w -> w instanceof Weapon && (((Weapon) w).getHolder() == null))
        .map(Weapon.class::cast)
        .collect(Collectors.toList()));

    if (nearbyWeapon != null) {
      double distanceToWeap = (nearbyWeapon.getTransform().getPos())
          .magnitude(this.getTransform().getPos());
      if (distanceToWeap < 80) {
        this.throwHoldingKey = true;
      }
    }

    state = state.next(targetPlayer, this, distanceToTarget, prevHealth);

    switch (state) {
      case IDLE:
        break;
      case CHASING:
        executeAction(FSA.CHASING);
        break;
      case FLEEING:
        executeAction(FSA.FLEEING);
        break;
      case ATTACKING:
        attackTarget(distanceToTarget);
        break;
    }

    updateStuckRecovery();
    targetTicks++;
    prevHealth = this.health;
    super.update();
  }

  @Override
  public void initialise(Group root, Settings settings) {
    super.initialise(root, settings);
    Random random = new Random();
    int[] newSkin = {random.nextInt(AccountData.SKIN_COUNT), random.nextInt(AccountData.SKIN_COUNT),
        random.nextInt(AccountData.SKIN_COUNT), random.nextInt(AccountData.SKIN_COUNT)};
    updateSkinRender(newSkin);
  }

  /**
   * Calculates the distance from the bot to the current target player
   *
   * @return The distance to the target player
   */
  private double calcDist() {
    Vector2 botPos = new Vector2((float) this.getX(), (float) this.getY());
    Vector2 targetPos = new Vector2((float) targetPlayer.getX(),
        (float) targetPlayer.getY());
    // Calculate the distance to the target
    return botPos.exactMagnitude(targetPos);
  }

  /**
   * Executes the action given the state the bot is in (Fleeing or Attacking)
   *
   * @param state The state the bot is in when this method is called.
   */
  private void executeAction(FSA state) {
    if (actionRepeatTicks > 0 && activePlanAction != null) {
      actionRepeatTicks--;
      applyMovementAction(activePlanAction);
      applyRecoveryMovement();
      return;
    }

    boolean[] action = null;

    if (state == FSA.CHASING) {
      synchronized (chasingPlan) {
        if (!chasingPlan.isEmpty()) {
          action = chasingPlan.remove(0);
        }
      }
    } else if (state == FSA.FLEEING) {
      synchronized (fleeingPlan) {
        if (!fleeingPlan.isEmpty()) {
          action = fleeingPlan.remove(0);
        }
      }
    }

    if (action != null) {
      activePlanAction = action;
      actionRepeatTicks = 1;
      applyMovementAction(action);
    } else {
      activePlanAction = null;
      moveDirectly(state);
    }

    applyRecoveryMovement();
  }

  private void applyMovementAction(boolean[] action) {
    this.jumpKey = action[Bot.KEY_JUMP];
    this.leftKey = action[Bot.KEY_LEFT];
    this.rightKey = action[Bot.KEY_RIGHT];
  }

  private void applyRecoveryMovement() {
    if (recoveryTicks > 0) {
      leftKey = recoveryLeft;
      rightKey = !recoveryLeft;
      jumpKey = true;
      recoveryTicks--;
    }
  }

  private void moveDirectly(FSA state) {
    if (targetPlayer == null) {
      return;
    }

    double horizontal = targetPlayer.getX() - getX();
    boolean targetLeft = horizontal < 0;
    boolean towardsTarget = state == FSA.CHASING;

    if (Math.abs(horizontal) > 24) {
      leftKey = targetLeft == towardsTarget;
      rightKey = targetLeft != towardsTarget;
    }

    if (targetPlayer.getY() + 35 < getY() && grounded) {
      jumpKey = true;
    }
  }

  private void attackTarget(double distanceToTarget) {
    if (targetPlayer == null) {
      return;
    }

    Vector2 enemyPosCenter = targetPlayer.getTransform().getPos()
        .add(targetPlayer.getTransform().getSize().mult(0.5f));

    if (aimTicks <= 0) {
      double aimError = Math.min(46, 10 + distanceToTarget * 0.025);
      aimOffsetX = (random.nextDouble() - 0.5) * aimError * 2;
      aimOffsetY = (random.nextDouble() - 0.5) * aimError * 1.35;
      aimTicks = AIM_UPDATE_TICKS + random.nextInt(6);
    }
    aimTicks--;

    mouseX = enemyPosCenter.getX() + aimOffsetX;
    mouseY = enemyPosCenter.getY() + aimOffsetY;

    applyCombatFootwork(distanceToTarget);
    applyRecoveryMovement();

    if (reactionTicks > 0) {
      reactionTicks--;
      return;
    }

    if (pauseTicks > 0) {
      pauseTicks--;
      return;
    }

    if (burstTicks <= 0) {
      burstTicks = holding != null && holding.isMelee() ? 5 + random.nextInt(7) : 3 + random.nextInt(8);
    }

    click = true;
    burstTicks--;
    if (burstTicks == 0) {
      pauseTicks = 8 + random.nextInt(18);
    }
  }

  private void applyCombatFootwork(double distanceToTarget) {
    if (targetPlayer == null) {
      return;
    }

    if (strafeTicks <= 0) {
      strafeTicks = 28 + random.nextInt(42);
      strafeLeft = random.nextBoolean();
    }
    strafeTicks--;

    boolean targetLeft = targetPlayer.getX() < getX();
    boolean wantsRange = holding != null && holding.isGun() && distanceToTarget < 190;
    boolean tooFarForMelee = holding != null && holding.isMelee() && distanceToTarget > 65;

    if (wantsRange) {
      leftKey = !targetLeft;
      rightKey = targetLeft;
    } else if (tooFarForMelee) {
      leftKey = targetLeft;
      rightKey = !targetLeft;
    } else if (strafeTicks < 18) {
      leftKey = strafeLeft;
      rightKey = !strafeLeft;
    }

    if (targetPlayer.getY() + 45 < getY() && grounded && random.nextInt(12) == 0) {
      jumpKey = true;
    }
  }

  private void updateStuckRecovery() {
    boolean tryingToMove = leftKey != rightKey;
    double horizontalMovement = Math.abs(getX() - lastX);

    if (tryingToMove && horizontalMovement < 0.8) {
      stuckTicks++;
    } else {
      stuckTicks = Math.max(0, stuckTicks - 2);
    }

    if (stuckTicks >= STUCK_TICKS) {
      recoveryLeft = rightKey || (!leftKey && random.nextBoolean());
      recoveryTicks = RECOVERY_TICKS + random.nextInt(8);
      stuckTicks = 0;
      synchronized (chasingPlan) {
        chasingPlan.clear();
      }
      synchronized (fleeingPlan) {
        fleeingPlan.clear();
      }
    }

    lastX = getX();
    lastY = getY();
  }

  /**
   * Updates the bot, used only by the path-finder when simulating in the world.
   */
  public void simulateUpdate() {
    super.update();
  }

  /**
   * Used by the path-finder to simulate the action of the bot, setting the movement booleans based
   * on the action given.
   *
   * @param action The action the bot is to take.
   */
  public void simulateAction(boolean[] action) {
    this.jumpKey = action[Bot.KEY_JUMP];
    this.leftKey = action[Bot.KEY_LEFT];
    this.rightKey = action[Bot.KEY_RIGHT];
  }

  /**
   * Used by the path-finder to simulate the bots position, doesnt have the same visual effects as
   * the applyInput() method.
   */
  public void simulateApplyInput() {
    if (rightKey) {
      rb.moveX(speed);
    }
    if (leftKey) {
      rb.moveX(speed * -1);
    }
    if (jumpKey && !jumped) {
      rb.moveY(jumpForce, 0.33333f);
      jumped = true;
    }
    if (grounded) {
      jumped = false;
    }
    if (click && holding != null) {
      holding.fire(mouseX, mouseY);
    }

    if (this.getHolding() != null) {
      this.getHolding().setX(this.getX() + 60);
      this.getHolding().setY(this.getY() + 70);
    }
  }

  /**
   * Finds the closest player to the bot.
   *
   * @return The target player
   */
  public Player findTarget() {
    allPlayers = new LinkedHashMap<>(levelHandler.getPlayers());
    allPlayers.putAll(levelHandler.getBotPlayerList());

    Player closest = null;
    double closestDistance = Double.POSITIVE_INFINITY;
    double committedDistance = Double.POSITIVE_INFINITY;
    Vector2 botPos = new Vector2((float) this.getX(), (float) this.getY());

    for (Map.Entry<UUID, Player> entry : allPlayers.entrySet()) {
      Player player = entry.getValue();

      if (player.equals(this) || !player.isActive()) {
        continue;
      }

      Vector2 playerPos = new Vector2((float) player.getX(), (float) player.getY());
      double distance = botPos.exactMagnitude(playerPos);
      if (distance < closestDistance) {
        closestDistance = distance;
        closest = player;
      }
      if (player.equals(committedTarget)) {
        committedDistance = distance;
      }
    }

    boolean committedTargetValid = committedTarget != null && committedTarget.isActive()
        && committedDistance < Double.POSITIVE_INFINITY;
    boolean committedTargetWorse = committedTargetValid && closest != null
        && closestDistance < committedDistance * 0.62;
    boolean targetExpired = targetTicks > TARGET_COMMIT_TICKS && closest != committedTarget;

    if (!committedTargetValid || committedTargetWorse || targetExpired) {
      committedTarget = closest;
      targetTicks = 0;
      reactionTicks = Math.max(reactionTicks, 5 + random.nextInt(9));
    }

    return committedTarget;
  }

  /**
   * Finds the closest pick-upable item
   *
   * @param allItems A list of all the items in the world.
   * @return The item that is the closest to the bot
   */
  public Weapon findClosestItem(List<Weapon> allItems) {
    Weapon closestWeap = null;
    Vector2 botPos = new Vector2((float) this.getX(), (float) this.getY());
    double targetDistance = Double.POSITIVE_INFINITY;
    Weapon holding = getHolding();
    int currentRank = holding == null ? 0 : holding.getWeaponRank();

    for (Weapon weap : allItems) {
      Vector2 itemPos = new Vector2((float) weap.getX(), (float) weap.getY());
      double distance = botPos.exactMagnitude(itemPos);

      if (distance < targetDistance &&
          (weap.getWeaponRank() > currentRank)) {
        targetDistance = distance;
        closestWeap = weap;
      }
    }

    return closestWeap;
  }

  /**
   * Set all of the movement booleans false.
   */
  private void setFalse() {
    jumpKey = false;
    leftKey = false;
    rightKey = false;
    click = false;
    throwHoldingKey = false;
  }

  /**
   * Returns the LevelHandler that was given to the bot on creation.
   *
   * @return LevelHandler
   */
  public LevelHandler getLevelHandler() {
    return levelHandler;
  }

  /**
   * Get the bots target player
   */
  public Player getTargetPlayer() {
    return targetPlayer;
  }

}
