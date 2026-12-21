# Multiplayer architecture

[Back to the README](../README.md) · [LAN instructions](playing.md#try-multiplayer-on-a-trusted-lan) · [Internet play](playing.md#play-over-the-internet)

The original multiplayer mode uses a separate [JavaFX server](../src/main/java/server/Server.java), not a headless service. The server opens a lobby, runs the shared simulation, and renders its own debug view of the world. Clients connect directly by address; there's no browser, matchmaking or relay.

```mermaid
sequenceDiagram
    participant C as Game client
    participant S as Desktop server
    C->>S: TCP 4445 — join and player details
    S-->>C: TCP 4445 — join accepted with UDP token, or lobby full
    S-->>C: TCP 4445 — lobby map and initial objects
    C->>S: UDP 4445 — hello from an ephemeral client port
    S-->>C: UDP reply to the observed client endpoint
    loop While connected
        C->>S: TCP 4445 — input, resend requests and heartbeat
        C->>S: UDP 4445 — repeat hello to keep the NAT mapping open
        Note over S: Apply queued inputs and run the simulation
        S-->>C: TCP 4445 — map changes, clock, objects, combat state and results
        S-->>C: UDP — frequent world-state updates to the observed client endpoint
        Note over C: Apply snapshots and smooth movement
    end
    C->>S: TCP 4445 — leave
```

- [`ConnectionHandler`](../src/main/java/client/handlers/networkHandlers/ConnectionHandler.java) opens both sockets. [`ServerReceiver`](../src/main/java/server/ServerReceiver.java) accepts joins and queues player inputs. TCP lines are bounded, and stalled or idle connections time out.
- The server only sends world updates after a UDP hello bearing the session token issued over TCP. It checks the hello's source IP against the TCP peer, then uses the observed UDP source IP and port for replies. Valid keepalives can refresh a changed port on the same IP. No inbound client port or forwarding rule is needed; clients on one machine use separate ephemeral ports.
- A map generation and sequence number let the client discard stale world updates. TCP carries map changes, the countdown at match start, initial or missing objects, final scores, and the next lobby. [`ClientNetworkManager`](../src/main/java/client/handlers/networkHandlers/ClientNetworkManager.java) applies updates and smooths remote movement. Message classes live in [`shared.packets`](../src/main/java/shared/packets).
- The client applies local movement input and can replay pending movement after a server update. The separate prediction flag in `ClientNetworkManager` is off; the server is responsible for the shared world simulation.

## Starting from the lobby

The server admits at most two players. The lobby says “You Must Kill them All to begin”; there is no ready button. Once both players have joined, fight until one remains. The server then picks a playlist map and starts the match timer. When the clock runs out, clients follow the server to the podium and back to the lobby. Quit or a closed TCP connection frees the player's slot, so they can rejoin. Solo play uses a separate path.

## Trust boundary

The UDP token identifies a joined session; it does not authenticate the host or encrypt either channel. The server doesn't deserialize objects from players, but the client still uses Java deserialization for objects supplied by the host. Use a trusted LAN or a private overlay network such as Tailscale, and only join a trusted host. Before treating the protocol as safe for public hosting, replace network object serialization with explicit, bounded messages for the object types the client spawns. Local map files can keep their existing format.
