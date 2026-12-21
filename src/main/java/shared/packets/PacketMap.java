package shared.packets;

/**
 * Reliable map transition and countdown for a LAN session.
 */
public class PacketMap extends Packet {

  private final String map;
  private final int generation;
  private final int seconds;


  public PacketMap(String map, int generation, int seconds) {
    packetID = PacketID.MAP.getID();
    this.map = map;
    this.generation = generation;
    this.seconds = seconds;
    data = packetID + "," + generation + "," + seconds + "," + map;
  }

  /**
   * Constructs a packet from a string of data
   *
   * @param data Packet data received from sender
   */
  public PacketMap(String data) {
    String[] unpackedData = data.split(",", 4);
    this.packetID = Integer.parseInt(unpackedData[0]);
    this.generation = Integer.parseInt(unpackedData[1]);
    this.seconds = Integer.parseInt(unpackedData[2]);
    this.map = unpackedData[3];
  }

  public String getMap() {
    return map;
  }

  public int getGeneration() {
    return generation;
  }

  public int getSeconds() {
    return seconds;
  }
}
