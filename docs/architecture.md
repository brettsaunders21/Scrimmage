# Game architecture

[Back to the README](../README.md) · [Multiplayer architecture](multiplayer.md)

Scrimmage is one Maven project with two JavaFX entry points. The client runs its own simulation for solo play. Multiplayer adds a separate server application that runs the simulation for connected clients. They share the same player, weapon, physics, and level code.

```mermaid
flowchart LR
    Client["client.main.Client<br/>Input, menus and rendering"]
    Server["server.Server<br/>Multiplayer simulation"]
    Shared["shared packages<br/>Players, weapons, physics and maps"]
    Bots["server.ai<br/>Bot decisions and pathfinding"]
    Editor["levelEditor<br/>Editors and map generation"]
    Assets["src/main/resources<br/>Maps, sprites, audio and UI"]
    Client -. "TCP 4445 join, input and leave; UDP 4445 hello and keepalives" .-> Server
    Server -. "TCP control; UDP world updates via the client-opened socket" .-> Client
    Client --> Shared
    Server --> Shared
    Client -->|"Solo opponents"| Bots
    Bots --> Shared
    Editor -->|"Saves maps through MapLoader"| Shared
    Shared --> Assets
    Client --> Assets
```

## What happens each frame?

The [client](../src/main/java/client/main/Client.java) uses a JavaFX `AnimationTimer`. It accumulates elapsed time toward a roughly 60 Hz simulation step and interpolates object positions for display. In solo mode it applies the local player's controls and bot decisions, checks collisions, and updates the world. In multiplayer it applies local movement input, reconciles it with server updates, and uses snapshot positions to smooth other entities.

```mermaid
flowchart TD
    Pulse["JavaFX pulse"]
    Mode{"Multiplayer?"}
    Local["Apply player and bot input<br/>Check collisions and update world"]
    Remote["Read server updates<br/>Send changed input and reconcile movement"]
    Draw["Interpolate positions<br/>Render scene and HUD"]
    Pulse --> Mode
    Mode -->|"No"| Local
    Mode -->|"Yes"| Remote
    Local --> Draw
    Remote --> Draw
    Draw --> Pulse
```

The shared world consists of [`GameObject`](../src/main/java/shared/gameObjects/GameObject.java) instances identified by UUID. Objects use components such as rigid bodies and colliders. Players are assembled from limbs, so losing a leg can change how high you jump. The [physics package](../src/main/java/shared/physics) and object components handle collision, and [`ObjectManager`](../src/main/java/shared/gameObjects/objects/ObjectManager.java) handles shared object timers.

## Bots, arenas and menus

- [`Bot`](../src/main/java/server/ai/Bot.java) extends `Player`. The solo menu fills open slots with bots. Their finite state machine switches behavior; separate chasing and fleeing threads use [`AStar`](../src/main/java/server/ai/pathFind/AStar.java) to plan movement. The plans drive the same kinds of controls a player has.
- [`LevelHandler`](../src/main/java/shared/handlers/levelHandler/LevelHandler.java) loads the world, tracks players and spawn points, sets the game state, and handles transitions. Menus are levels too: they store buttons and scenery as game objects. Solo matches pick arenas with replacement from [`playlist1`](../src/main/resources/maps/playlist1).
- [`MapLoader`](../src/main/java/shared/handlers/levelHandler/MapLoader.java) reads and writes Java-serialized game objects and map metadata, not a text level format. The [`levelEditor`](../src/main/java/levelEditor) package contains the original tooling for assembling and saving them. Use the bundled maps, not files from untrusted sources.

## Rendering, sound and tests

The client layers JavaFX groups for the background, game objects, lighting, HUD, and overlays. It scales the scene from a 1920×1080 world to the window. Sprites, music, sound effects and the Kenney font live in [`src/main/resources`](../src/main/resources); see the original [asset credits](../src/main/resources/CREDITS.md) and [music notes](../src/main/resources/audio/MUSIC_NOTES.md).

Run `mvn test` for the [JUnit suite](../src/test/java). It covers areas such as collision, rigid bodies, weapons, map loading, packet formats, bot pathfinding, and account data. A successful test run does not launch either JavaFX application or play a LAN match.
