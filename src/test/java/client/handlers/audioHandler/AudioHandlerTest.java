package client.handlers.audioHandler;

import client.main.Settings;
import java.io.File;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class AudioHandlerTest {

  @Rule
  public TemporaryFolder folder = new TemporaryFolder();

  @Test
  public void missingEffectDoesNotInterruptGameplay() throws Exception {
    File effects = folder.newFolder();
    Settings settings = new Settings(null, null) {
      @Override
      public String getSFXPath() {
        return effects.getPath();
      }
    };

    new AudioHandler(settings, true).playSFX("FART");
    new AudioHandler(settings, true).playSFX("FART");
  }
}
