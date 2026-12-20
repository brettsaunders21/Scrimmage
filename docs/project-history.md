# Project History & Stats

[Back to the README](../README.md) · [Original project website](https://togetherinthelight.wordpress.com/)

Scrimmage started with an “Inital Commit” (spelling preserved) on **18 January 2019**. By **1 April**, six university teammates had made a game with fighting bots, flying limbs, a level editor, a soundtrack and a winner's podium. This is a snapshot of that original build, not a tally of the work to get it running again.

## From Hello World to the podium

```mermaid
timeline
    title The university build, January to April 2019
    section January
        18–19 Jan : Initial commit : Hello World
        22 Jan : A basic level editor
        27 Jan : Start to networking
    section February
        3 Feb : A main menu with buttons
        11 Feb : The player can jump : A working bot
    section March
        8 Mar : Laser beams and jump pads : An achievements prototype
        24–25 Mar : The explosive launcher reaches the weapon spawner
        28 Mar : Podiums working
    section April
        1 Apr : The last university-era commit sets up the automated build
```

**74 calendar days**, **72 days with a commit**, and **1,973 commits**. The busiest day was **21 February**, with **122 commits**. The busiest week started **4 March**, with **435**. And **471 commits** landed from **10 p.m. through 3:59 a.m.**, by the clocks recorded in Git. That's nearly one in four.

## Six people, one game

The original README credits each teammate with a different corner of Scrimmage:

| Teammate | What they built |
| --- | --- |
| **Brett Saunders** | Networking, game engine, rendering, audio, game logic, achievements, scoring, and integration |
| **Harry Levick** | The bots and their AI |
| **Faisal Alrajhi** | Physics, accounts, and particles |
| **Henry Fung** | Combat |
| **Matt Hooper** | UI, lighting, effects, and animation |
| **Likkan Chung** | Level editor, audio, and settings |

```mermaid
pie showData
    title University-era commits by author
    "Henry Fung" : 481
    "Brett Saunders" : 443
    "Likkan Chung" : 350
    "Harry Levick" : 307
    "Faisal Alrajhi" : 304
    "Matt Hooper" : 88
```

The chart counts commits, not effort. A single commit might contain a whole piece of artwork, one stubborn bug fix, or a merge that brought several people's work together.

## What was in the box?

The original snapshot had **746 tracked files**, including **519 game resource files**. Among them: **467 images**, **14 audio files**, and **31 map files**. Ten of those maps are in the solo rotation; the rest include menus, lobbies, and other saved arena copies.

| Part of the game | Java files | Lines |
| --- | ---: | ---: |
| Shared world: players, weapons, physics and more | 142 | 16,317 |
| Client: menus, controls, sound and effects | 22 | 3,097 |
| Server and bots | 9 | 2,322 |
| Level editor and map generation | 2 | 1,794 |

There were also **67 tests** across **12 test classes**. That left room for both “does the sword work?” and “does the bot know where to go?”

## A few messages worth keeping

- **18 January** — [“Inital Commit”](https://github.com/brettsaunders21/Scrimmage/commit/1001b7d4)
- **11 February** — [“Player can now jump”](https://github.com/brettsaunders21/Scrimmage/commit/cd724b02) and [“working bot”](https://github.com/brettsaunders21/Scrimmage/commit/d54c0ab4) on the same day
- **9 March** — [“Laser Coloured Blocks level, really hard to stay alive”](https://github.com/brettsaunders21/Scrimmage/commit/0f632db3)
- **11 March** — [“Fixed jump-pad stopping its jump-paddingness”](https://github.com/brettsaunders21/Scrimmage/commit/b7f268b8)
- **28 March** — [“Podiums working”](https://github.com/brettsaunders21/Scrimmage/commit/0f0eb3ce)

<details>
<summary>How these numbers were counted</summary>

History stops at the original branch tip, [`7a1f9bea`](https://github.com/brettsaunders21/Scrimmage/commit/7a1f9bea). Commit totals include merges and count every distinct commit that leads to that snapshot; both original and branch copies count if Git records them as distinct. Author aliases are grouped under the six names in the original README. Dates use each commit's recorded author time, and weeks start on Monday. File, line, and test counts are from that same snapshot. Lines include blanks and comments; the size table covers game Java files, not test files.

</details>
