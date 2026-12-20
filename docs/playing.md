# Playing Scrimmage

[Back to the README](../README.md)

The quickest way back into Scrimmage is **Singleplayer**. You play against bots for three minutes. Be the last one standing to score; a new arena is picked after each round, and the match ends at the podium.

## Set up and launch

You need a desktop session, JDK 17, Maven, and a checkout containing the restored build. Maven downloads JavaFX for your platform on the first run.

### macOS: Apple Silicon or Intel

With [Homebrew](https://brew.sh/) installed:

```sh
brew install openjdk@17 maven
export JAVA_HOME="$(brew --prefix openjdk@17)/libexec/openjdk.jdk/Contents/Home"
mvn -version
mvn javafx:run
```

Run the last two commands from the repository root (the folder containing `pom.xml`). On Apple Silicon, use native Apple Silicon Homebrew and Java; on Intel, use the Intel builds. You don't need to install a separate JavaFX SDK. The macOS dependencies are available for both architectures; the game itself was smoke-tested on Ubuntu, not macOS.

### Linux and Windows

- **Ubuntu/Debian:** install `openjdk-17-jdk` and `maven` with your package manager. Run from a graphical desktop with GTK 3 available, then use `mvn javafx:run` in the repo root.
- **Windows:** install a JDK 17 and Apache Maven, put Maven's `bin` on your `PATH`, and point `JAVA_HOME` to the JDK 17 installation. Run `mvn javafx:run` in PowerShell from the repo root. Windows was not smoke-tested.

On any platform, `mvn -version` should say it is using Java 17. The regular JAR from `mvn package` isn't a standalone launcher; use the Maven command above.

## Controls

| Default | Action |
| --- | --- |
| **A** / **D** | Move left / right |
| **W** | Jump |
| **Mouse** | Aim |
| **Left click** | Attack: punch, swing, or fire what you're holding |
| **F** | Throw your held weapon |
| **Esc** | Open or close the in-game settings overlay |

Run into a loose weapon when you're empty-handed to pick it up. If you're already holding one, throw it first.

Use **Settings** on the main menu to rebind keys, adjust music and sound effects separately, or change the player count for your next solo match. The count includes you; the other slots fill with bots. Music starts muted by default, so raise its slider if you want the original soundtrack.

## Maps

Singleplayer draws at random from the ten maps in [the arena playlist](../src/main/resources/maps/playlist1). You can get the same arena twice in a row. There's no map picker in the solo menu. Menus and the lobby use their own maps.

## Try multiplayer on a trusted LAN

Multiplayer is the original experimental mode. The server startup was verified; joining and finishing a two-player match were not, and the original lobby may not advance. Use Singleplayer if you just want to play.

1. On the host MacBook or other desktop, run this in a terminal from the repository root and keep the **SERVER** window open:
   ```sh
   mvn -Djavafx.mainClass=server.Server javafx:run
   ```
2. On each player's device, launch `mvn javafx:run`. Choose **Multiplayer**, type the host's LAN IP address in the field, then click **Join**. The host can run a client in a second terminal; use a separate device for the other client, since clients bind the same local port.
3. If a local firewall prompts, allow TCP **4445** inbound on the host and UDP **4446** inbound on each client on that trusted network.

Keep it on a private, trusted LAN. Don't port-forward it or put it on a public server. It's a desktop server with a window, not a web service or a headless container. See [Multiplayer architecture](multiplayer.md) for the original lobby and network limitations.

## Troubleshooting

| Symptom | What to try |
| --- | --- |
| The game opens in a tiny window | Resize it from a corner or maximize it. |
| Maps, audio, or menus are missing | Launch from the repository root, not from `target/` or a copied JAR. The game reads assets from `src/main/resources`. |
| Maven reports the wrong Java version | Set `JAVA_HOME` to JDK 17 and check `mvn -version` again. |
| Maven Central returns HTTP 429 | Retry after the rate limit clears; this isn't an in-game error. |
| Login or registration doesn't work | The legacy account screen depends on an external database that wasn't verified. Singleplayer doesn't need login. |
