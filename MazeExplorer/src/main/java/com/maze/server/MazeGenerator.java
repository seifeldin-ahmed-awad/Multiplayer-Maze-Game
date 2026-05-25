package com.maze.server;

import com.maze.model.MazeMap;

import java.util.*;

/**
 * MazeGenerator — procedurally generates a maze using Recursive Backtracking (DFS).
 * Runs on the maze-generator thread between rounds.
 */
public class MazeGenerator {

    /**
     * Generate a maze of given width x height using the provided seed.
     * Adds collectibles, traps, and moving walls.
     */
    public static MazeMap generate(long seed, int width, int height) {
        Random rng = new Random(seed);

        // Ensure odd dimensions for proper DFS maze
        int w = (width % 2 == 0) ? width + 1 : width;
        int h = (height % 2 == 0) ? height + 1 : height;

        int[][] grid = new int[h][w]; // 1 = wall, 0 = path

        // Fill everything with walls
        for (int[] row : grid) Arrays.fill(row, 1);

        // DFS carve paths starting from (1,1)
        carve(grid, 1, 1, rng);

        // Place start and exit
        grid[1][1] = 0;
        grid[h - 2][w - 2] = 0;

        MazeMap maze = new MazeMap(w, h, grid, seed);
        maze.setStart(1, 1);
        maze.setExit(h - 2, w - 2);

        // Collectibles removed

        // Find the correct path from start to exit using BFS
        Set<String> correctPath = findCorrectPath(grid, 1, 1, w - 2, h - 2);

        // Collect all open tiles NOT on the correct path
        List<int[]> wrongTiles = new ArrayList<>();
        for (int y = 1; y < h - 1; y++) {
            for (int x = 1; x < w - 1; x++) {
                if (grid[y][x] != 0) continue;
                if (maze.isStart(x, y) || maze.isExit(x, y)) continue;
                if (correctPath.contains(x + "," + y)) continue;
                wrongTiles.add(new int[]{x, y});
            }
        }

        // Shuffle and pick 6
        Collections.shuffle(wrongTiles, rng);
        int trapCount = Math.min(6, wrongTiles.size());
        for (int i = 0; i < trapCount; i++) {
            maze.addTrap(wrongTiles.get(i)[0], wrongTiles.get(i)[1]);
        }

        // Moving walls removed — they blocked solutions

        return maze;
    }

    /** BFS to find the shortest path from start to exit. Returns set of "x,y" tiles on the path. */
    private static Set<String> findCorrectPath(int[][] grid, int sx, int sy, int ex, int ey) {
        int h = grid.length;
        int w = grid[0].length;
        Map<String, String> cameFrom = new HashMap<>();
        Queue<int[]> queue = new LinkedList<>();
        String startKey = sx + "," + sy;
        queue.add(new int[]{sx, sy});
        cameFrom.put(startKey, null);

        int[][] dirs = {{0,1},{0,-1},{1,0},{-1,0}};
        while (!queue.isEmpty()) {
            int[] cur = queue.poll();
            int cx = cur[0], cy = cur[1];
            if (cx == ex && cy == ey) break;
            for (int[] d : dirs) {
                int nx = cx + d[0], ny = cy + d[1];
                if (nx < 0 || ny < 0 || nx >= w || ny >= h) continue;
                if (grid[ny][nx] != 0) continue;
                String key = nx + "," + ny;
                if (cameFrom.containsKey(key)) continue;
                cameFrom.put(key, cx + "," + cy);
                queue.add(new int[]{nx, ny});
            }
        }

        // Reconstruct path
        Set<String> path = new HashSet<>();
        String cur = ex + "," + ey;
        while (cur != null) {
            path.add(cur);
            cur = cameFrom.get(cur);
        }
        return path;
    }

    /** Recursive backtracking DFS to carve maze paths. */
    private static void carve(int[][] grid, int x, int y, Random rng) {
        int[][] directions = {{0, -2}, {0, 2}, {-2, 0}, {2, 0}};
        shuffleArray(directions, rng);

        for (int[] dir : directions) {
            int nx = x + dir[0];
            int ny = y + dir[1];

            if (ny > 0 && ny < grid.length - 1 && nx > 0 && nx < grid[0].length - 1
                    && grid[ny][nx] == 1) {
                // Carve wall between current and next
                grid[y + dir[1] / 2][x + dir[0] / 2] = 0;
                grid[ny][nx] = 0;
                carve(grid, nx, ny, rng);
            }
        }
    }

    private static void shuffleArray(int[][] arr, Random rng) {
        for (int i = arr.length - 1; i > 0; i--) {
            int j = rng.nextInt(i + 1);
            int[] tmp = arr[i];
            arr[i] = arr[j];
            arr[j] = tmp;
        }
    }
}
