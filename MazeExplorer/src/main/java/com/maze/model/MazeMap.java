package com.maze.model;

import java.util.*;

/**
 * MazeMap — holds the maze grid, collectibles, traps, moving walls, start/exit positions.
 */
public class MazeMap {

    private final int width;
    private final int height;
    private final int[][] grid; // 0 = path, 1 = wall
    private final long seed;

    private int startX, startY;
    private int exitX, exitY;

    // Collectibles: key = "x,y", value = type
    private final Map<String, String> collectibles = new HashMap<>();
    // Traps: set of "x,y"
    private final Set<String> traps = new HashSet<>();
    // Moving walls: set of "x,y" — these toggle between wall/path
    private final Set<String> movingWalls = new HashSet<>();
    private boolean movingWallsOpen = false;

    public MazeMap(int width, int height, int[][] grid, long seed) {
        this.width = width;
        this.height = height;
        this.grid = grid;
        this.seed = seed;
    }

    public void setStart(int x, int y) { startX = x; startY = y; }
    public void setExit(int exitY, int exitX) { this.exitX = exitX; this.exitY = exitY; }

    public int getStartX() { return startX; }
    public int getStartY() { return startY; }
    public int getWidth()  { return width; }
    public int getHeight() { return height; }
    public long getSeed()  { return seed; }
    public int[][] getGrid() { return grid; }

    public boolean isWall(int x, int y) {
        if (x < 0 || y < 0 || x >= width || y >= height) return true;
        if (movingWalls.contains(x + "," + y)) return !movingWallsOpen;
        return grid[y][x] == 1;
    }

    public boolean isExit(int x, int y) {
        return x == exitX && y == exitY;
    }

    public boolean isStart(int x, int y) {
        return x == startX && y == startY;
    }

    public void addCollectible(int x, int y, String type) {
        collectibles.put(x + "," + y, type);
    }

    public boolean isCollectible(int x, int y) {
        return collectibles.containsKey(x + "," + y);
    }

    /** Returns collectible type if present, removes it, else null. */
    public String checkCollectible(int x, int y) {
        return collectibles.remove(x + "," + y);
    }

    public void addTrap(int x, int y) {
        traps.add(x + "," + y);
    }

    public boolean isTrap(int x, int y) {
        return traps.contains(x + "," + y);
    }

    public void addMovingWall(int x, int y) {
        movingWalls.add(x + "," + y);
    }

    /** Toggle moving walls open/closed. Called by a timer on the server. */
    public void toggleMovingWalls() {
        movingWallsOpen = !movingWallsOpen;
    }

    public boolean isMovingWallsOpen() { return movingWallsOpen; }
    public Set<String> getMovingWalls() { return movingWalls; }
    public Map<String, String> getCollectibles() { return collectibles; }
    public Set<String> getTraps() { return traps; }

    /**
     * Serialize maze to a compact string for network transmission.
     * Format: width:height:seed:gridData:collectibles:traps:movingWalls:startX:startY:exitX:exitY
     */
    public String serialize() {
        StringBuilder sb = new StringBuilder();
        sb.append(width).append(":").append(height).append(":").append(seed).append(":");

        // Grid as flat string of 0s and 1s
        for (int y = 0; y < height; y++)
            for (int x = 0; x < width; x++)
                sb.append(grid[y][x]);

        sb.append(":");
        // Collectibles: x,y,type|x,y,type|...
        collectibles.forEach((pos, type) -> sb.append(pos).append(",").append(type).append("|"));
        sb.append(":");
        // Traps: x,y|x,y|...
        traps.forEach(pos -> sb.append(pos).append("|"));
        sb.append(":");
        // Moving walls
        movingWalls.forEach(pos -> sb.append(pos).append("|"));
        sb.append(":");
        sb.append(startX).append(":").append(startY).append(":");
        sb.append(exitX).append(":").append(exitY);

        return sb.toString();
    }

    /** Deserialize a maze from the serialized string format. */
    public static MazeMap deserialize(String data) {
        String[] parts = data.split(":");
        int w = Integer.parseInt(parts[0]);
        int h = Integer.parseInt(parts[1]);
        long seed = Long.parseLong(parts[2]);
        String gridData = parts[3];

        int[][] grid = new int[h][w];
        int idx = 0;
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                grid[y][x] = gridData.charAt(idx++) - '0';

        MazeMap maze = new MazeMap(w, h, grid, seed);

        // Collectibles
        if (parts.length > 4 && !parts[4].isEmpty()) {
            for (String entry : parts[4].split("\\|")) {
                if (entry.isEmpty()) continue;
                String[] ep = entry.split(",");
                maze.addCollectible(Integer.parseInt(ep[0]), Integer.parseInt(ep[1]), ep[2]);
            }
        }
        // Traps
        if (parts.length > 5 && !parts[5].isEmpty()) {
            for (String pos : parts[5].split("\\|")) {
                if (pos.isEmpty()) continue;
                String[] pp = pos.split(",");
                maze.addTrap(Integer.parseInt(pp[0]), Integer.parseInt(pp[1]));
            }
        }
        // Moving walls
        if (parts.length > 6 && !parts[6].isEmpty()) {
            for (String pos : parts[6].split("\\|")) {
                if (pos.isEmpty()) continue;
                String[] pp = pos.split(",");
                maze.addMovingWall(Integer.parseInt(pp[0]), Integer.parseInt(pp[1]));
            }
        }
        // Start / Exit
        if (parts.length > 10) {
            maze.setStart(Integer.parseInt(parts[7]), Integer.parseInt(parts[8]));
            maze.setExit(Integer.parseInt(parts[9]), Integer.parseInt(parts[10]));
        }

        return maze;
    }
}
