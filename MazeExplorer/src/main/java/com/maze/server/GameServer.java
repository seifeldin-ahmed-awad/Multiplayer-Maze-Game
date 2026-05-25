package com.maze.server;

import com.maze.model.Player;
import com.maze.model.MazeMap;
import com.maze.database.DatabaseManager;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * GameServer — Multiplayer Maze Explorer
 * Accepts client connections, manages game state, broadcasts position updates every 100ms.
 */
public class GameServer {

    public static final int PORT = 5555;
    private static final int BROADCAST_INTERVAL_MS = 100;

    private final Map<Integer, ClientHandler> clients = new ConcurrentHashMap<>();
    private final Map<Integer, Player> players = new ConcurrentHashMap<>();
    private MazeMap currentMaze;
    private int nextPlayerId = 1;
    private boolean gameRunning = false;

    private final DatabaseManager db = new DatabaseManager();
    private final ScheduledExecutorService broadcastScheduler = Executors.newSingleThreadScheduledExecutor();
    private final ExecutorService mazeGenExecutor = Executors.newSingleThreadExecutor();

    public static void main(String[] args) {
        new GameServer().start();
    }

    public void start() {
        db.connect();
        generateNewMaze();

        // Broadcast position updates every 100ms (networking thread)
        broadcastScheduler.scheduleAtFixedRate(this::broadcastPositions,
                0, BROADCAST_INTERVAL_MS, TimeUnit.MILLISECONDS);

        System.out.println("[SERVER] Multiplayer Maze Explorer started on port " + PORT);

        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            while (true) {
                Socket clientSocket = serverSocket.accept();
                int playerId = nextPlayerId++;
                Player player = new Player(playerId, "Player" + playerId,
                        currentMaze.getStartX(), currentMaze.getStartY());
                players.put(playerId, player);

                ClientHandler handler = new ClientHandler(clientSocket, playerId, this);
                clients.put(playerId, handler);
                new Thread(handler, "ClientThread-" + playerId).start();

                System.out.println("[SERVER] Player " + playerId + " connected from " + clientSocket.getInetAddress());
                broadcastMessage("PLAYER_JOINED:" + playerId + ":" + player.getName());
            }
        } catch (IOException e) {
            System.err.println("[SERVER] Error: " + e.getMessage());
        }
    }

    /** Generate a new maze on a separate thread (maze-generator thread). */
    public void generateNewMaze() {
        mazeGenExecutor.submit(() -> {
            System.out.println("[SERVER] Generating new maze...");
            long seed = System.currentTimeMillis();
            currentMaze = MazeGenerator.generate(seed, 25, 25);
            db.saveMazeSeed(seed, currentMaze.getWidth(), currentMaze.getHeight());
            System.out.println("[SERVER] Maze generated with seed: " + seed);
            broadcastMaze();
        });
    }

    /** Broadcast all player positions to every connected client. */
    private void broadcastPositions() {
        if (players.isEmpty()) return;
        StringBuilder sb = new StringBuilder("POSITIONS:");
        for (Player p : players.values()) {
            sb.append(p.getId()).append(",")
              .append(p.getX()).append(",")
              .append(p.getY()).append(";");
        }
        broadcastMessage(sb.toString());
    }

    /** Send the current maze layout to all clients. */
    public void broadcastMaze() {
        if (currentMaze == null) return;
        broadcastMessage("MAZE:" + currentMaze.serialize());
    }

    public void broadcastMessage(String message) {
        for (ClientHandler ch : clients.values()) {
            ch.sendMessage(message);
        }
    }

    public void sendToPlayer(int playerId, String message) {
        ClientHandler ch = clients.get(playerId);
        if (ch != null) ch.sendMessage(message);
    }

    public void updatePlayerPosition(int playerId, int x, int y) {
        Player p = players.get(playerId);
        if (p == null || currentMaze == null) return;

        // Collision check
        if (currentMaze.isWall(x, y)) return;

        p.setX(x);
        p.setY(y);

        // Check if player reached the exit
        if (currentMaze.isExit(x, y)) {
            long clearTime = p.getElapsedTime();
            System.out.println("[SERVER] Player " + playerId + " reached the exit in " + clearTime + "ms!");
            db.saveFastestClear(p.getName(), clearTime, currentMaze.getSeed());
            broadcastMessage("PLAYER_WON:" + playerId + ":" + clearTime);
            generateNewMaze(); // Start new round
        }

        // Check collectibles
        String collectible = currentMaze.checkCollectible(x, y);
        if (collectible != null) {
            p.addScore(10);
            broadcastMessage("COLLECTIBLE_PICKED:" + playerId + ":" + collectible);
        }

        // Check traps
        if (currentMaze.isTrap(x, y)) {
            p.applyTrap();
            sendToPlayer(playerId, "TRAP_HIT:" + x + ":" + y);
            broadcastMessage("PLAYER_TRAPPED:" + playerId);
        }
    }

    public void removePlayer(int playerId) {
        clients.remove(playerId);
        Player p = players.remove(playerId);
        if (p != null) {
            db.savePlayerStats(p.getName(), p.getScore(), p.getGamesPlayed());
            broadcastMessage("PLAYER_LEFT:" + playerId);
            System.out.println("[SERVER] Player " + playerId + " disconnected.");
        }
    }

    public MazeMap getCurrentMaze() { return currentMaze; }
    public Map<Integer, Player> getPlayers() { return players; }
}
