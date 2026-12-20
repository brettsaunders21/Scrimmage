package client.handlers.audioHandler;

import client.handlers.audioHandler.MusicAssets.PLAYLIST;
import client.main.Settings;
import java.io.File;
import java.util.ArrayList;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javafx.scene.media.AudioClip;
import javafx.scene.media.Media;
import javafx.scene.media.MediaException;
import javafx.scene.media.MediaPlayer;

/**
 * Handles the audio (SFX and Music) for the game
 */
public class AudioHandler {

  private static final Map<String, Optional<AudioClip>> EFFECTS = new ConcurrentHashMap<>();
  private static final ExecutorService MUSIC = Executors.newSingleThreadExecutor(task -> {
    Thread thread = new Thread(task, "Scrimmage music");
    thread.setDaemon(true);
    return thread;
  });

  private MediaPlayer musicPlayer;
  private AudioClip effectClip;
  private Settings settings;

  private int trackPos = 0;
  private ArrayList<String> playlist = new ArrayList<>();
  private boolean playingPlaylist = false;
  private PLAYLIST currentPlaylist;
  private boolean active;

  private MusicAssets musicAssets;
  private EffectsAssets effectsAssets;

  public AudioHandler(Settings settings, boolean active) {
    this.settings = settings;
    this.active = active;
    musicAssets = new MusicAssets(settings);
    effectsAssets = new EffectsAssets(settings);
  }

  /**
   * Starts game music and continuously plays it. Stops previous track if a new one is played.
   *
   * @param trackName Music resource to play
   */
  public void playMusic(String trackName) {
    if (active) {
      double volume = settings.getMusicVolume();
      MUSIC.execute(() -> playTrack(trackName, volume));
    }
  }

  private void playTrack(String trackName, double volume) {
    disposeMusicPlayer();
    String path = musicAssets.getTrackPath(trackName);
    if (path != null) {
      try {
        musicPlayer = new MediaPlayer(new Media(new File(path).toURI().toString()));
        musicPlayer.setVolume(volume);
        musicPlayer.play();
      } catch (MediaException e) {
        disposeMusicPlayer();
      }
    }
  }

  /**
   * Starts playing a specified music playlist (specified in MusicAssets). Loops at the end of the
   * playlist.
   *
   * @param playlistSet The playlist of type PLAYLIST, from MusicAssets, to play
   */
  public void playMusicPlaylist(PLAYLIST playlistSet) {
    if (active) {
      double volume = settings.getMusicVolume();
      MUSIC.execute(() -> startPlaylist(playlistSet, volume));
    }
  }

  private void startPlaylist(PLAYLIST playlistSet, double volume) {
    if (playlistSet != currentPlaylist) {
      trackPos = 0;
    }
    currentPlaylist = playlistSet;
    playingPlaylist = true;
    playlist = musicAssets.getPlaylist(playlistSet);
    playTrack(playlist.get(trackPos), volume);
    MediaPlayer track = musicPlayer;
    if (track != null) {
      track.setOnEndOfMedia(() -> MUSIC.execute(() -> {
        if (musicPlayer == track) {
          incrementTrack();
          startPlaylist(playlistSet, track.getVolume());
        }
      }));
    }
  }

  /**
   * Stop any game music from playing
   */
  public void stopMusic() {
    if (active) {
      MUSIC.execute(() -> {
        if (musicPlayer != null && playingPlaylist) {
          incrementTrack();
        }
        disposeMusicPlayer();
      });
    }
  }

  private void disposeMusicPlayer() {
    if (musicPlayer != null) {
      musicPlayer.dispose();
      musicPlayer = null;
    }
  }

  /**
   * Plays in game sound effect. Sound effects can overlap. Can be stopped with stopSFX()
   *
   * @param trackName sound effect resource
   */
  public void playSFX(String trackName) {
    if (active) {
      String path = effectsAssets.getTrackPath(trackName);
      if (path != null) {
        effectClip = EFFECTS.computeIfAbsent(path, AudioHandler::loadEffect).orElse(null);
        if (effectClip != null) {
          try {
            effectClip.play(settings.getSoundEffectVolume());
          } catch (MediaException e) {
            EFFECTS.put(path, Optional.empty());
          }
        }
      }
    }
  }

  private static Optional<AudioClip> loadEffect(String path) {
    try {
      return Optional.of(new AudioClip(new File(path).toURI().toString()));
    } catch (MediaException e) {
      return Optional.empty();
    }
  }

  /**
   * Increment the track index, for use in playlist
   */
  private void incrementTrack() {
    trackPos++;
    if (trackPos == playlist.size()) {
      trackPos = 0;
    }
  }

  /**
   * Stops the current sound effect from playing
   */
  public void stopSFX() {
    if (active && effectClip != null) {
      effectClip.stop();
    }
  }

  /**
   * Set the volume of the music to play at the volume defined in settings
   */
  public void updateMusicVolume() {
    if (active) {
      double volume = settings.getMusicVolume();
      MUSIC.execute(() -> {
        if (musicPlayer != null) {
          musicPlayer.setVolume(volume);
        }
      });
    }
  }

  /**
   * If this AudioHandler is active
   *
   * @return The state of this handler. Active is true if it plays sounds
   */
  public boolean getActive() {
    return this.active;
  }

  /**
   * Sets the state of the AudioHandler. True if it plays sound
   *
   * @param active boolean state of the handler
   */
  public void setActive(boolean active) {
    this.active = active;
  }
}
