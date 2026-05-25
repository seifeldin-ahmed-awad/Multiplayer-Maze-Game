package com.maze.client;

import com.maze.model.MazeMap;
import com.maze.model.Player;

import java.io.*;
import java.net.Socket;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;

public class GameClient {

    private static final String SERVER_HOST = "127.0.0.1";
    private static final int    SERVER_PORT = 5555;

    private Socket socket;
    private PrintWriter out;
    private BufferedReader in;

    private int myPlayerId = -1;
    private MazeMap currentMaze;
    private final Map<Integer, int[]> playerPositions = new ConcurrentHashMap<>();


    private Consumer<MazeMap> onMazeReceived;
    private Consumer<Map<Integer, int[]>> onPositionsUpdated;
    private Consumer<String> onMessageReceived;
    private Runnable onDisconnected;

    private final ScheduledExecutorService syncScheduler = Executors.newSingleThreadScheduledExecutor();

    public void connect(String host, int port) throws IOException {
        socket = new Socket(host, port);
        out = new PrintWriter(new BufferedWriter(new OutputStreamWriter(socket.getOutputStream())), true);
        in  = new BufferedReader(new InputStreamReader(socket.getInputStream()));

        
        Thread listenThread = new Thread(this::listenLoop, "ClientListenThread");
        listenThread.setDaemon(true);
        listenThread.start();

        System.out.println("[CLIENT] Connected to server at " + host + ":" + port);
    }

    public void connect() throws IOException {
        connect(SERVER_HOST, SERVER_PORT);
    }

    private void listenLoop() {
        try {
            String line;
            while ((line = in.readLine()) != null) {
                handleServerMessage(line.trim());
            }
        } catch (IOException e) {
            System.out.println("[CLIENT] Disconnected from server.");
        } finally {
            if (onDisconnected != null) onDisconnected.run();
        }
    }

    private void handleServerMessage(String msg) {
        if (msg.startsWith("YOUR_ID:")) {
            myPlayerId = Integer.parseInt(msg.substring(8));
            System.out.println("[CLIENT] Assigned player ID: " + myPlayerId);

        } else if (msg.startsWith("MAZE:")) {
            String mazeData = msg.substring(5);
            currentMaze = MazeMap.deserialize(mazeData);
            System.out.println("[CLIENT] Maze received: " + currentMaze.getWidth()
                    + "x" + currentMaze.getHeight());
            if (onMazeReceived != null) onMazeReceived.accept(currentMaze);

        } else if (msg.startsWith("POSITIONS:")) {
            parsePositions(msg.substring(10));
            if (onPositionsUpdated != null) onPositionsUpdated.accept(playerPositions);

        } else if (msg.startsWith("PLAYER_WON:")) {
            String[] parts = msg.split(":");
            int winnerId = Integer.parseInt(parts[1]);
            long time = Long.parseLong(parts[2]);
            String notice = "Player " + winnerId + " won in " + time + "ms!";
            if (onMessageReceived != null) onMessageReceived.accept("WIN:" + notice);

        } else if (msg.startsWith("PLAYER_JOINED:")) {
            String[] parts = msg.split(":");
            if (onMessageReceived != null)
                onMessageReceived.accept("JOIN:Player " + parts[2] + " joined.");

        } else if (msg.startsWith("PLAYER_LEFT:")) {
            int leftId = Integer.parseInt(msg.split(":")[1]);
            playerPositions.remove(leftId);
            if (onMessageReceived != null)
                onMessageReceived.accept("LEAVE:Player " + leftId + " left.");

        } else if (msg.startsWith("CHAT:")) {
            String[] parts = msg.split(":", 3);
            if (onMessageReceived != null)
                onMessageReceived.accept("CHAT:[Player " + parts[1] + "] " + parts[2]);

        } else if (msg.startsWith("TRAP_HIT:")) {
            if (onMessageReceived != null)
                onMessageReceived.accept("TRAP:You hit a trap! Frozen for 2 seconds.");

        } else if (msg.startsWith("COLLECTIBLE_PICKED:")) {
            String[] parts = msg.split(":");
            if (onMessageReceived != null)
                onMessageReceived.accept("COLLECT:Player " + parts[1] + " picked up " + parts[2]);

        } else if (msg.equals("PONG")) {
            // Keep-alive response — ignore
        }
    }

    private void parsePositions(String data) {
        if (data.isEmpty()) return;
        for (String entry : data.split(";")) {
            if (entry.isEmpty()) continue;
            String[] parts = entry.split(",");
            if (parts.length == 3) {
                try {
                    int id = Integer.parseInt(parts[0]);
                    int x  = Integer.parseInt(parts[1]);
                    int y  = Integer.parseInt(parts[2]);
                    playerPositions.put(id, new int[]{x, y});
                } catch (NumberFormatException ignored) {}
            }
        }
    }

    /** Send a move command to the server. */
    public void sendMove(int x, int y) {
        if (out != null) out.println("MOVE:" + x + ":" + y);
    }

    /** Send a chat message. */
    public void sendChat(String text) {
        if (out != null) out.println("CHAT:" + text);
    }

    public void disconnect() {
        try {
            if (socket != null) socket.close();
        } catch (IOException ignored) {}
        syncScheduler.shutdownNow();
    }

    // ── Callback setters ──
    public void setOnMazeReceived(Consumer<MazeMap> cb)              { onMazeReceived = cb; }
    public void setOnPositionsUpdated(Consumer<Map<Integer, int[]>> cb) { onPositionsUpdated = cb; }
    public void setOnMessageReceived(Consumer<String> cb)            { onMessageReceived = cb; }
    public void setOnDisconnected(Runnable cb)                       { onDisconnected = cb; }

    public int getMyPlayerId()                    { return myPlayerId; }
    public MazeMap getCurrentMaze()               { return currentMaze; }
    public Map<Integer, int[]> getPlayerPositions() { return playerPositions; }
}
