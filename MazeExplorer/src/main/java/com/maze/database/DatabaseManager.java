package com.maze.database;

import java.sql.*;

public class DatabaseManager {

    private static final String DB_URL = "jdbc:sqlite:maze_explorer.db";

    private Connection connection;

    public void connect() {
        try {
            connection = DriverManager.getConnection(DB_URL);
            System.out.println("[DB] Connected to SQLite database (maze_explorer.db)");
            createTables();
        } catch (SQLException e) {
            System.err.println("[DB] Connection failed: " + e.getMessage());
        }
    }

    /** Create all required tables if they don't exist. */
    private void createTables() throws SQLException {
        Statement stmt = connection.createStatement();

        // FastestClears — tracks who cleared the maze fastest
        stmt.execute("""
            CREATE TABLE IF NOT EXISTS FastestClears (
                id             INTEGER PRIMARY KEY AUTOINCREMENT,
                player_name    TEXT    NOT NULL,
                clear_time_ms  INTEGER NOT NULL,
                maze_seed      INTEGER NOT NULL,
                cleared_at     DATETIME DEFAULT CURRENT_TIMESTAMP
            )
        """);

        // MazeSeed — stores generated maze seeds and dimensions
        stmt.execute("""
            CREATE TABLE IF NOT EXISTS MazeSeed (
                id         INTEGER PRIMARY KEY AUTOINCREMENT,
                seed       INTEGER NOT NULL,
                width      INTEGER NOT NULL,
                height     INTEGER NOT NULL,
                created_at DATETIME DEFAULT CURRENT_TIMESTAMP
            )
        """);

        // PlayerStats — cumulative stats per player
        stmt.execute("""
            CREATE TABLE IF NOT EXISTS PlayerStats (
                id           INTEGER PRIMARY KEY AUTOINCREMENT,
                player_name  TEXT    NOT NULL UNIQUE,
                total_score  INTEGER DEFAULT 0,
                games_played INTEGER DEFAULT 0,
                last_seen    DATETIME DEFAULT CURRENT_TIMESTAMP
            )
        """);

        // TrapPlacement — logs where traps were placed in each maze
        stmt.execute("""
            CREATE TABLE IF NOT EXISTS TrapPlacement (
                id        INTEGER PRIMARY KEY AUTOINCREMENT,
                maze_seed INTEGER NOT NULL,
                trap_x    INTEGER NOT NULL,
                trap_y    INTEGER NOT NULL
            )
        """);

        stmt.close();
        System.out.println("[DB] Tables verified/created.");
    }

    public void saveFastestClear(String playerName, long clearTimeMs, long mazeSeed) {
        if (connection == null) return;
        try {
            PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO FastestClears (player_name, clear_time_ms, maze_seed) VALUES (?, ?, ?)");
            ps.setString(1, playerName);
            ps.setLong(2, clearTimeMs);
            ps.setLong(3, mazeSeed);
            ps.executeUpdate();
            ps.close();
            System.out.println("[DB] Saved fastest clear: " + playerName + " in " + clearTimeMs + "ms");
        } catch (SQLException e) {
            System.err.println("[DB] saveFastestClear error: " + e.getMessage());
        }
    }

    /** Save a maze seed record. */
    public void saveMazeSeed(long seed, int width, int height) {
        if (connection == null) return;
        try {
            PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO MazeSeed (seed, width, height) VALUES (?, ?, ?)");
            ps.setLong(1, seed);
            ps.setInt(2, width);
            ps.setInt(3, height);
            ps.executeUpdate();
            ps.close();
        } catch (SQLException e) {
            System.err.println("[DB] saveMazeSeed error: " + e.getMessage());
        }
    }

    /** Save or update player stats. */
    public void savePlayerStats(String playerName, int score, int gamesPlayed) {
        if (connection == null) return;
        try {
            // SQLite upsert using INSERT OR REPLACE with accumulated values
            PreparedStatement ps = connection.prepareStatement("""
                INSERT INTO PlayerStats (player_name, total_score, games_played)
                VALUES (?, ?, ?)
                ON CONFLICT(player_name) DO UPDATE SET
                    total_score  = total_score + excluded.total_score,
                    games_played = games_played + excluded.games_played,
                    last_seen    = CURRENT_TIMESTAMP
            """);
            ps.setString(1, playerName);
            ps.setInt(2, score);
            ps.setInt(3, gamesPlayed);
            ps.executeUpdate();
            ps.close();
        } catch (SQLException e) {
            System.err.println("[DB] savePlayerStats error: " + e.getMessage());
        }
    }

    /** Save trap placements for a maze. */
    public void saveTrapPlacement(long mazeSeed, int x, int y) {
        if (connection == null) return;
        try {
            PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO TrapPlacement (maze_seed, trap_x, trap_y) VALUES (?, ?, ?)");
            ps.setLong(1, mazeSeed);
            ps.setInt(2, x);
            ps.setInt(3, y);
            ps.executeUpdate();
            ps.close();
        } catch (SQLException e) {
            System.err.println("[DB] saveTrapPlacement error: " + e.getMessage());
        }
    }

    /** Get top fastest clears for leaderboard display. */
    public ResultSet getTopClears(int limit) {
        if (connection == null) return null;
        try {
            PreparedStatement ps = connection.prepareStatement(
                "SELECT player_name, clear_time_ms, cleared_at FROM FastestClears ORDER BY clear_time_ms ASC LIMIT ?");
            ps.setInt(1, limit);
            return ps.executeQuery();
        } catch (SQLException e) {
            System.err.println("[DB] getTopClears error: " + e.getMessage());
            return null;
        }
    }

    public void close() {
        try {
            if (connection != null) connection.close();
        } catch (SQLException ignored) {}
    }
}