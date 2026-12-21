package shared.packets;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class PacketMapTest {

  @Test
  public void roundTripsMapGenerationAndMatchClock() {
    String map = "src/main/resources/maps/playlist1/map3.map";
    PacketMap decoded = new PacketMap(new PacketMap(map, 17, 60).getString());
    assertEquals(PacketID.MAP.getID(), decoded.getPacketID());
    assertEquals(map, decoded.getMap());
    assertEquals(17, decoded.getGeneration());
    assertEquals(60, decoded.getSeconds());
  }
}
