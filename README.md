
![Scrimmage](src/main/resources/menus/cropped-scrimmagelogo.png)

[Project Website](https://togetherinthelight.wordpress.com/)

Scrimmage is a multiplayer, free for all death match. Players gain score by being the last player remaining in the map. Once this has happened, the map is changed and all players are spawned in again, and the players again fight to the death. The game is terminated by a timer. When the timer runs out, the players are shown on a podium, in the order of their scores.


## Download

Get a desktop build from [GitHub Releases](https://github.com/brettsaunders21/Scrimmage/releases). The macOS, Windows, and Linux downloads include Java. See the [player guide](docs/playing.md#download) for which file to choose and how to open it. If no release is listed yet, run from source below.

## Getting started

Scrimmage is a desktop game. From the repository root, with **JDK 17** and **Maven** installed:

```sh
mvn javafx:run
```

Choose **Singleplayer** to jump into a match against bots, without an account or server.

## Docs

- [Player guide](docs/playing.md) — install on a MacBook, Linux, or Windows; learn the controls and try LAN play.
- [Arena guide](docs/levels/README.md) — see the new arenas and what inspired them.
- [Game architecture](docs/architecture.md) — find your way around the code, game loop, bots, and maps.
- [Multiplayer architecture](docs/multiplayer.md) — see how the original client and server talk and where the LAN mode is unfinished.
- [Project History & Stats](docs/project-history.md) — revisit the university build through its milestones, commit messages, and team stats.

## Developers

Core areas of focus:

* **Brett Saunders** - Networking, GameEngine, Rendering, Audio, GameLogic, Achievements and Scoring, Integration
* **Harry Levick** - AI
* **Faisal Alrajhi** - Physics, Accounts, Particle System
* **Henry Fung** - Combat
* **Matt Hooper** - UI, Lighting and Effects Systems, Animation System
* **Likkan Chung** - Level Editor, Audio, Settings
