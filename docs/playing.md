# Playing Scrimmage

[Back to the README](../README.md)

The quickest way back into Scrimmage is **Singleplayer**. You play against bots for three minutes. Be the last one standing to score; a new arena is picked after each round, and the match ends at the podium.

## Download

Pick a desktop build from [GitHub Releases](https://github.com/brettsaunders21/Scrimmage/releases) and extract the whole archive. The downloads include Java; you don't need Maven or a JDK. If no release is listed yet, use the source instructions below.

| Platform | Download | Open |
| --- | --- | --- |
| macOS, Apple Silicon | `Scrimmage-macos-arm64.zip` | `Scrimmage.app` |
| macOS, Intel | `Scrimmage-macos-x64.zip` | `Scrimmage.app` |
| Windows, x64 | `Scrimmage-windows-x64.zip` | `Scrimmage/Scrimmage.exe` |
| Linux, x64 | `Scrimmage-linux-x64.tar.gz` | `Scrimmage/bin/Scrimmage` from a graphical desktop with GTK 3 |

The Mac app isn't signed with an Apple Developer ID or notarized. For a download you trust, try Control-clicking the app and selecting **Open**, or use **System Settings → Privacy & Security → Open Anyway** after the first blocked attempt. If macOS still blocks the trusted download, open Terminal in the folder containing the app and run `xattr -dr com.apple.quarantine Scrimmage.app` to clear quarantine for this app only.

## Run from source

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

Singleplayer and multiplayer draw at random from [the arena playlist](../src/main/resources/maps/playlist1). You can get the same arena twice in a row. There's no map picker in the solo menu. Menus and the lobby use their own maps.

See [the arena guide](levels/README.md) for the new levels and what inspired them.

## Try multiplayer on a trusted LAN

Multiplayer is for two players. Once both have joined, fight in the lobby until one remains to start the timed match. After the podium, both players return to the lobby for another match. Escape → **Quit** leaves the session; you can join again without restarting the server.

1. On the host MacBook or other desktop, open the bundled **ScrimmageServer** launcher and keep the **SERVER** window open. On Mac it's inside `Scrimmage.app/Contents/MacOS/`; on Windows it's next to `Scrimmage.exe`; on Linux it's in `Scrimmage/bin/`. If running from source, use this from the repository root:
   ```sh
   mvn -Djavafx.mainClass=server.Server javafx:run
   ```
2. Open the same version of the game for each player. Choose **Multiplayer**, type the LAN IP shown in the **SERVER** window title, then click **Join**. Two clients can run on the same device. An extra player gets a lobby-full message.
3. Allow inbound **TCP and UDP 4445** on the host. Players don't need to open or forward any ports; world updates come back through the UDP socket the client opened. On macOS, allow access if a **Local Network** permission or firewall prompt appears. If you previously declined, check **System Settings → Privacy & Security → Local Network** and **System Settings → Network → Firewall → Options**. If joining times out or is refused, check the address, that ScrimmageServer is open, and the firewall settings. If you can join but world updates don't arrive, check UDP 4445 on the host.

ScrimmageServer is still a desktop app with a window, not a web service or a headless container. See [Multiplayer architecture](multiplayer.md) for the lobby and protocol details.

## Play over the internet

**Recommended: use a private Tailscale network.** Install Tailscale on the host and player devices, and give the players access to the host. Start ScrimmageServer and have players join the host's **Tailscale IP** instead of the LAN address in its window. Allow TCP and UDP 4445 from the private network in the host firewall. No router forwarding is needed. Join only servers you trust.

**Direct connections** require forwarding both **TCP and UDP 4445** on the host's router to the host's LAN IP, and allowing the same ports in the host firewall. Remote players would join the router's public IP (shown on its Internet or WAN page). Players don't forward anything on their own routers. If the ISP uses carrier-grade NAT, the host may not have a reachable public IPv4 address; use Tailscale instead. **Don't open those ports to the unrestricted internet:** the game protocol isn't encrypted or authenticated and clients still load serialized objects from the host. Use the private network, or restrict any direct forwarding/firewall access to the trusted players' addresses.

Both sides must use the outbound-only protocol; older builds expecting UDP 4446 won't work. To use another port, set the same Java property `scrimmage.port` on the server and clients (for example `JAVA_TOOL_OPTIONS=-Dscrimmage.port=4545`) and use it for both TCP and UDP.

## Troubleshooting

| Symptom | What to try |
| --- | --- |
| Maps, audio, or menus are missing | Keep the extracted app and its files together. If running from source, launch from the repository root, not from `target/` or a copied JAR. |
| Maven reports the wrong Java version | Set `JAVA_HOME` to JDK 17 and check `mvn -version` again. |
| Maven Central returns HTTP 429 | Retry after the rate limit clears; this isn't an in-game error. |
| Login or registration doesn't work | The legacy account screen requires a separately configured database and is off by default. Singleplayer doesn't need login. |
