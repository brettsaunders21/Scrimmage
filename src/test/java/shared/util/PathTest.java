package shared.util;

import static org.junit.Assert.assertEquals;

import java.io.File;
import org.junit.Test;

public class PathTest {

  @Test
  public void parse() {
    String output = Path.parse("images", "player", "walking.png");

    assertEquals(output, "images" + File.separator + "player" + File.separator + "walking.png");
  }

  @Test
  public void convertUsesBundledResourcesWhenConfigured() {
    String key = "scrimmage.resources";
    String previous = System.getProperty(key);
    try {
      System.clearProperty(key);
      assertEquals(Path.parse("src", "main", "resources", "menus", "lobby.map"),
          Path.convert("src/main/resources/menus/lobby.map"));

      String bundled = Path.parse("Scrimmage.app", "app", "resources");
      System.setProperty(key, bundled);
      assertEquals(Path.parse(bundled, "menus", "lobby.map"),
          Path.convert("src/main/resources/menus/lobby.map"));
      assertEquals(Path.parse("images", "logo.png"), Path.convert("images/logo.png"));
    } finally {
      if (previous == null) {
        System.clearProperty(key);
      } else {
        System.setProperty(key, previous);
      }
    }
  }
}
