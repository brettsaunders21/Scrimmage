package server.ai;

import java.util.List;
import server.ai.pathFind.AStar;
import shared.gameObjects.players.Player;

/**
 * Thread to handle Bot fleeing behaviour
 */
public class FleeingThread extends Thread {

  /**
   * The shared path with the bot
   */
  public List<boolean[]> plan;
  /**
   * The respecive bot
   */
  Bot bot;
  /**
   * The path-finder used to find the best path
   */
  AStar pathFinder;
  /**
   * The bots target
   */
  Player targetPlayer;
  /**
   * The time delay used at the end of each loop
   */
  int TIME_TO_SLEEP = 300;

  /**
   * Create a new thread
   *
   * @param bot The respective bot
   * @param plan The shared plan
   */
  public FleeingThread(Bot bot, List<boolean[]> plan) {
    this.bot = bot;
    this.plan = plan;
    pathFinder = new AStar(bot, bot.getLevelHandler());
    setName("Fleeing Calculator " + bot.getUUID());
    setDaemon(true);
  }

  @Override
  public void run() {
    while (!isInterrupted()) {

      targetPlayer = bot.getTargetPlayer();
      List<boolean[]> tempList = pathFinder.optimise(targetPlayer, FSA.FLEEING);
      synchronized (plan) {
        if (isInterrupted()) {
          return;
        }
        plan.clear();
        plan.addAll(tempList);
      }

      try {
        Thread.sleep(TIME_TO_SLEEP);
      } catch (InterruptedException e) {
        interrupt();
      }

    }
  }

  /**
   * Terminated the main thread loop
   */
  public void terminate() {
    interrupt();
  }

}
