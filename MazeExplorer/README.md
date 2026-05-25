# Project 10: Multiplayer Maze Explorer
**CCY2001 — Intermediate Level**

A real-time multiplayer maze game where players navigate a procedurally generated maze simultaneously. First to reach the exit wins. Players appear as coloured dots, with collectibles, traps, fog-of-war, and moving walls.

---

## Project Structure

```
MazeExplorer/
├── pom.xml                          ← Maven build file
├── database_setup.sql               ← MySQL schema
└── src/main/java/com/maze/
    ├── server/
    │   ├── GameServer.java          ← TCP server, game loop, broadcasts
    │   ├── ClientHandler.java       ← Per-client socket thread
    │   └── MazeGenerator.java      ← Procedural maze (DFS backtracking)
    ├── client/
    │   ├── MazeApp.java             ← JavaFX entry point
    │   ├── MazeView.java            ← Canvas renderer + mini-map + fog-of-war
    │   └── GameClient.java          ← Socket client + position-sync thread
    ├── model/
    │   ├── MazeMap.java             ← Maze grid, collectibles, traps, moving walls
    │   └── Player.java              ← Player state
    └── database/
        └── DatabaseManager.java     ← MySQL: FastestClears, MazeSeed, PlayerStats, TrapPlacement
```

---

## Features Covered

| Requirement        | Implementation |
|--------------------|----------------|
| **Networking**     | TCP sockets — position updates broadcast every 100ms |
| **Threads**        | Position-sync thread + maze-generator thread (between rounds) |
| **JavaFX**         | Tile-based canvas, smooth movement, mini-map overlay |
| **Database**       | MySQL — FastestClears, MazeSeed, PlayerStats, TrapPlacement |
| **Moving walls**   | Toggle open/closed on a timer |
| **Fog of war**     | Only nearby tiles visible (toggleable) |
| **Collectibles**   | Stars scattered in maze, +10 score each |
| **Traps**          | Freeze player for 2 seconds on contact |
| **Coloured dots**  | Each player rendered in a unique colour |

---

## Prerequisites

- Java 17+ → https://adoptium.net
- Maven 3.8+ → https://maven.apache.org/download.cgi
- **No MySQL needed** — uses SQLite (file-based, zero install)
- **No JavaFX download needed** — Maven downloads it automatically

---

## Setup & Run

### 1. Build (downloads all dependencies automatically)
```bash
cd MazeExplorer
mvn clean package
```

### 2. Start the Server
```bash
java -jar target/MazeExplorer-server.jar
```
This creates `maze_explorer.db` automatically in the project folder.

### 3. Start Clients (one per player)
```bash
mvn javafx:run
```
Enter the server IP in the connect dialog (`127.0.0.1` for local).
Run multiple instances for multiplayer.

---

## Controls

| Key | Action |
|-----|--------|
| Arrow keys / WASD | Move player |
| Enter (chat box) | Send chat message |
| Fog of War checkbox | Toggle fog |

---

## Protocol Design

```
Client connects → Server assigns player ID
Server → Client: YOUR_ID:<id>
Server → Client: MAZE:<serialized maze data>

Every 100ms:
  Server → All Clients: POSITIONS:id,x,y;id,x,y;...

On move:
  Client → Server: MOVE:<x>:<y>

On win:
  Server → All: PLAYER_WON:<id>:<time_ms>
  Server generates new maze → new round begins
```
