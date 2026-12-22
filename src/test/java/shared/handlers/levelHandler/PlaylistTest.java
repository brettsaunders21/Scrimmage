package shared.handlers.levelHandler;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class PlaylistTest {

  @Rule
  public TemporaryFolder directory = new TemporaryFolder();

  @Test
  public void loadsActualMapFilesWithoutAssumingConsecutiveNumbers() throws Exception {
    File legacy = directory.newFile("map10.map");
    File named = directory.newFile("crate-crossing.map");
    directory.newFile("README.md");
    directory.newFolder("other.map");

    var playlist = LevelHandler.loadPlaylist(directory.getRoot());
    assertEquals(2, playlist.size());
    assertEquals(named.getPath(), playlist.get(0).getPath());
    assertEquals(legacy.getPath(), playlist.get(1).getPath());
    assertTrue(playlist.stream().allMatch(map -> new File(map.getPath()).isFile()));
  }
}
