package server;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ServerTest {

  @Test
  public void startsOnlyWhenOnePlayerSurvivesTheReadyLobby() {
    assertFalse(Server.shouldStartMatch(ServerState.WAITING_FOR_PLAYERS, 1));
    assertFalse(Server.shouldStartMatch(ServerState.WAITING_FOR_READYUP, 2));
    assertFalse(Server.shouldStartMatch(ServerState.WAITING_FOR_READYUP, 0));
    assertTrue(Server.shouldStartMatch(ServerState.WAITING_FOR_READYUP, 1));
    assertFalse(Server.shouldStartMatch(ServerState.IN_GAME, 1));
  }
}
