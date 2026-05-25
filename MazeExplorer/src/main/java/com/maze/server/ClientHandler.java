package com.maze.server;

import java.io.*;
import java.net.Socket;

/**
 * ClientHandler — handles communication with a single connected client.
 * Runs on its own thread.
 */
public class ClientHandler implements Runnable {

    private final Socket socket;
    private final int playerId;
    private final GameServer server;
    private PrintWriter out;
    private BufferedReader in;

    public ClientHandler(Socket socket, int playerId, GameServer server) {
        this.socket = socket;
        this.playerId = playerId;
        this.server = server;
    }

    @Override
    public void run() {
        try {
            out = new PrintWriter(new BufferedWriter(new OutputStreamWriter(socket.getOutputStream())), true);
            in  = new BufferedReader(new InputStreamReader(socket.getInputStream()));

            // Send player their ID and current maze
            sendMessage("YOUR_ID:" + playerId);
            server.broadcastMaze();

            String line;
            while ((line = in.readLine()) != null) {
                handleMessage(line.trim());
            }
        } catch (IOException e) {
            System.out.println("[SERVER] Player " + playerId + " connection lost.");
        } finally {
            server.removePlayer(playerId);
            try { socket.close(); } catch (IOException ignored) {}
        }
    }

    private void handleMessage(String msg) {
        // Expected formats:
        // MOVE:x:y          — player moved to tile (x, y)
        // CHAT:text         — chat message
        // PING              — keep-alive

        if (msg.startsWith("MOVE:")) {
            String[] parts = msg.split(":");
            if (parts.length == 3) {
                try {
                    int x = Integer.parseInt(parts[1]);
                    int y = Integer.parseInt(parts[2]);
                    server.updatePlayerPosition(playerId, x, y);
                } catch (NumberFormatException ignored) {}
            }
        } else if (msg.startsWith("CHAT:")) {
            String text = msg.substring(5);
            server.broadcastMessage("CHAT:" + playerId + ":" + text);
        } else if (msg.equals("PING")) {
            sendMessage("PONG");
        }
    }

    public void sendMessage(String message) {
        if (out != null) {
            out.println(message);
        }
    }
}
