package com.maze.model;

/**
 * Player — represents a connected player's state.
 */
public class Player {

    private final int id;
    private String name;
    private int x, y;
    private int score;
    private int gamesPlayed;
    private boolean trapped;
    private long trapEndTime;
    private final long joinTime;

    // Assigned color index for rendering (coloured dots)
    private final int colorIndex;
    private static int colorCounter = 0;

    public Player(int id, String name, int startX, int startY) {
        this.id = id;
        this.name = name;
        this.x = startX;
        this.y = startY;
        this.score = 0;
        this.gamesPlayed = 0;
        this.joinTime = System.currentTimeMillis();
        this.colorIndex = colorCounter++ % 8; // 8 distinct colors
    }

    public int getId()          { return id; }
    public String getName()     { return name; }
    public int getX()           { return x; }
    public int getY()           { return y; }
    public int getScore()       { return score; }
    public int getGamesPlayed() { return gamesPlayed; }
    public int getColorIndex()  { return colorIndex; }

    public void setX(int x) { this.x = x; }
    public void setY(int y) { this.y = y; }
    public void setName(String name) { this.name = name; }

    public void addScore(int points) { this.score += points; }

    public void incrementGamesPlayed() { this.gamesPlayed++; }

    /** Apply trap effect — player is frozen for 2 seconds. */
    public void applyTrap() {
        trapped = true;
        trapEndTime = System.currentTimeMillis() + 2000;
    }

    public boolean isTrapped() {
        if (trapped && System.currentTimeMillis() > trapEndTime) {
            trapped = false;
        }
        return trapped;
    }

    /** Returns elapsed time since the player joined (for fastest clear tracking). */
    public long getElapsedTime() {
        return System.currentTimeMillis() - joinTime;
    }

    @Override
    public String toString() {
        return "Player{id=" + id + ", name=" + name + ", x=" + x + ", y=" + y
                + ", score=" + score + "}";
    }
}
