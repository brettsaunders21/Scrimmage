# Multiplayer architecture

[Back to the README](../README.md) · [LAN instructions](playing.md#try-multiplayer-on-a-trusted-lan)

The original multiplayer mode uses a separate [JavaFX server](../src/main/java/server/Server.java), not a headless service. The server opens a lobby, runs the shared simulation, and renders its own debug view of the world. Clients connect directly by address; there's no browser, matchmaking or relay.

```mermaid
sequenceDiagram
    participant C as Game client
    participant S as Desktop server
    C->>S: TCP 4445 — join and player details
    S-->>C: UDP 4446 — initial objects
    loop While connected
        C->>S: TCP 4445 — input and object resend requests
        Note over S: Apply queued inputs and run the simulation
        S-->>C: UDP 4446 — world snapshots and updates
        Note over C: Apply snapshots and smooth movement
    end
```

- [`ConnectionHandler`](../src/main/java/client/handlers/networkHandlers/ConnectionHandler.java) opens the TCP connection and listens for UDP updates. [`ServerReceiver`](../src/main/java/server/ServerReceiver.java) accepts joins and queues player inputs. Client requests are line-based messages.
- The server addresses UDP replies to each client's IP on port **4446**. Most updates are text packets; initial and requested objects can also be Java-serialized. [`ClientNetworkManager`](../src/main/java/client/handlers/networkHandlers/ClientNetworkManager.java) applies updates to known objects, requests unknown ones, and smooths remote movement from buffered positions. Message classes live in [`shared.packets`](../src/main/java/shared/packets).
- The client applies local movement input and can replay pending movement after a server update. The separate prediction flag in `ClientNetworkManager` is off; the server is responsible for the shared world simulation.

## Starting from the lobby

The server expects two players. The lobby says “You Must Kill them All to begin”; there is no ready button. Once both players have joined, fight until one remains. The server then picks a playlist map and starts the match timer. Solo play uses a separate path.

Use one client per machine on a trusted LAN: both client processes would otherwise try to bind the same UDP port. Do not expose the server or clients to the public internet; the original protocol lacks transport authentication and includes serialized objects.
