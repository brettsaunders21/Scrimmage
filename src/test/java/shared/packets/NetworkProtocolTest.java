package shared.packets;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import org.junit.Test;

public class NetworkProtocolTest {

  @Test
  public void readsBoundedLinesAndDiscardsIncompleteFrames() throws IOException {
    BufferedReader reader = new BufferedReader(new StringReader("PING\r\nLEAVE\npartial"));
    assertEquals("PING", NetworkProtocol.readLine(reader, 5, 5000));
    assertEquals("LEAVE", NetworkProtocol.readLine(reader, 5, 5000));
    assertNull(NetworkProtocol.readLine(reader, 7, 5000));
  }

  @Test
  public void rejectsOversizedUnterminatedLines() {
    BufferedReader reader = new BufferedReader(new StringReader("123456"));
    assertThrows(IOException.class, () -> NetworkProtocol.readLine(reader, 5, 5000));
  }
}
