package server;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.UUID;
import org.junit.Test;
import shared.packets.PacketJoin;

public class ServerTest {

  @Test
  public void startsOnlyWhenOnePlayerSurvivesTheReadyLobby() {
    assertFalse(Server.shouldStartMatch(ServerState.WAITING_FOR_PLAYERS, 1));
    assertFalse(Server.shouldStartMatch(ServerState.WAITING_FOR_READYUP, 2));
    assertFalse(Server.shouldStartMatch(ServerState.WAITING_FOR_READYUP, 0));
    assertTrue(Server.shouldStartMatch(ServerState.WAITING_FOR_READYUP, 1));
    assertFalse(Server.shouldStartMatch(ServerState.IN_GAME, 1));
  }

  @Test
  public void rejectsMalformedJoinsBeforeRegistration() {
    UUID player = UUID.randomUUID();
    UUID leg = UUID.randomUUID();
    String join = new PacketJoin(player, "NEWUSER", 500, 200, leg, UUID.randomUUID(),
        UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
        UUID.randomUUID(), UUID.randomUUID(), new int[4]).getString();
    assertEquals(player, ServerReceiver.parseJoin(join).getClientID());
    assertThrows(IllegalArgumentException.class,
        () -> ServerReceiver.parseJoin(join.replace("500.0", "NaN")));
    assertThrows(IllegalArgumentException.class,
        () -> ServerReceiver.parseJoin(join.replace(leg.toString(), player.toString())));
    assertThrows(IllegalArgumentException.class,
        () -> ServerReceiver.parseJoin(join.substring(0, join.length() - 1) + "999"));
  }
}
