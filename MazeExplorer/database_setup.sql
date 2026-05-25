-- ============================================================
-- Project 10: Multiplayer Maze Explorer — Database Setup
-- CCY2001
-- Run this script once to create the database and tables.
-- ============================================================

CREATE DATABASE IF NOT EXISTS maze_explorer;
USE maze_explorer;

-- Tracks the fastest maze completions
CREATE TABLE IF NOT EXISTS FastestClears (
    id             INT AUTO_INCREMENT PRIMARY KEY,
    player_name    VARCHAR(50)  NOT NULL,
    clear_time_ms  BIGINT       NOT NULL,
    maze_seed      BIGINT       NOT NULL,
    cleared_at     TIMESTAMP    DEFAULT CURRENT_TIMESTAMP
);

-- Stores each procedurally generated maze seed
CREATE TABLE IF NOT EXISTS MazeSeed (
    id         INT AUTO_INCREMENT PRIMARY KEY,
    seed       BIGINT  NOT NULL,
    width      INT     NOT NULL,
    height     INT     NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Cumulative player statistics
CREATE TABLE IF NOT EXISTS PlayerStats (
    id           INT AUTO_INCREMENT PRIMARY KEY,
    player_name  VARCHAR(50) NOT NULL UNIQUE,
    total_score  INT         DEFAULT 0,
    games_played INT         DEFAULT 0,
    last_seen    TIMESTAMP   DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

-- Records where traps were placed in each maze
CREATE TABLE IF NOT EXISTS TrapPlacement (
    id        INT AUTO_INCREMENT PRIMARY KEY,
    maze_seed BIGINT NOT NULL,
    trap_x    INT    NOT NULL,
    trap_y    INT    NOT NULL
);

-- Sample leaderboard query
-- SELECT player_name, clear_time_ms, cleared_at
-- FROM FastestClears
-- ORDER BY clear_time_ms ASC
-- LIMIT 10;
