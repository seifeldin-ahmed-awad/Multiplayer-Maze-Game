package com.maze.client;

import com.maze.model.MazeMap;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.*;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.stage.Stage;

import java.io.IOException;
import java.util.Map;

/**
 * MazeView — JavaFX tile-based canvas renderer with mini-map overlay.
 * Handles fog-of-war, player dots, collectibles, traps, and moving walls.
 */
public class MazeView {

    private static final int TILE_SIZE   = 24;
    private static final int MINIMAP_SIZE = 150;
    private static final int FOG_RADIUS  = 5; // tiles visible around player

    // Player colors (coloured dots)
    private static final Color[] PLAYER_COLORS = {
        Color.CYAN, Color.LIME, Color.ORANGE, Color.MAGENTA,
        Color.YELLOW, Color.RED, Color.DEEPSKYBLUE, Color.HOTPINK
    };

    private final GameClient client;
    private MazeMap maze;

    private Canvas mazeCanvas;
    private Canvas minimapCanvas;
    private TextArea chatArea;
    private TextField chatInput;
    private Label statusLabel;
    private Label scoreLabel;

    private int playerX = 1, playerY = 1;
    private boolean fogOfWar = true;
    private boolean frozen = false;

    private final BorderPane root = new BorderPane();

    public MazeView(GameClient client) {
        this.client = client;
        buildUI();
        setupClientCallbacks();
    }

    private void buildUI() {
        // ── Main maze canvas ──
        mazeCanvas = new Canvas(600, 600);
        mazeCanvas.setFocusTraversable(true);

        // ── Mini-map overlay ──
        minimapCanvas = new Canvas(MINIMAP_SIZE, MINIMAP_SIZE);

        StackPane canvasStack = new StackPane(mazeCanvas, minimapCanvas);
        StackPane.setAlignment(minimapCanvas, Pos.TOP_RIGHT);
        StackPane.setMargin(minimapCanvas, new Insets(5));

        // ── Right panel: chat + controls ──
        chatArea = new TextArea();
        chatArea.setEditable(false);
        chatArea.setWrapText(true);
        chatArea.setPrefHeight(400);
        chatArea.setStyle("-fx-font-size: 12px;");

        chatInput = new TextField();
        chatInput.setPromptText("Type a message...");
        chatInput.setOnAction(e -> sendChat());

        Button sendBtn = new Button("Send");
        sendBtn.setOnAction(e -> sendChat());

        HBox chatBox = new HBox(5, chatInput, sendBtn);
        chatBox.setPadding(new Insets(5));

        // Fog of war toggle
        CheckBox fogToggle = new CheckBox("Fog of War");
        fogToggle.setSelected(true);
        fogToggle.setOnAction(e -> {
            fogOfWar = fogToggle.isSelected();
            renderMaze();
        });

        statusLabel = new Label("Not connected");
        statusLabel.setStyle("-fx-text-fill: orange; -fx-font-weight: bold;");

        scoreLabel = new Label("Score: 0");
        scoreLabel.setStyle("-fx-font-weight: bold;");

        VBox rightPanel = new VBox(10,
            new Label("Chat"),
            chatArea,
            chatBox,
            new Separator(),
            fogToggle,
            statusLabel,
            scoreLabel
        );
        rightPanel.setPadding(new Insets(10));
        rightPanel.setPrefWidth(250);

        // ── Controls hint ──
        Label hint = new Label("Arrow keys or WASD to move");
        hint.setStyle("-fx-font-size: 11px; -fx-text-fill: gray;");
        HBox bottom = new HBox(hint);
        bottom.setPadding(new Insets(5));

        root.setCenter(canvasStack);
        root.setRight(rightPanel);
        root.setBottom(bottom);
        root.setStyle("-fx-background-color: #1a1a2e;");
    }

    private void setupClientCallbacks() {
        client.setOnMazeReceived(m -> Platform.runLater(() -> {
            maze = m;
            playerX = maze.getStartX();
            playerY = maze.getStartY();
            renderMaze();
            renderMinimap();
            statusLabel.setText("Connected — Playing");
            statusLabel.setStyle("-fx-text-fill: lime; -fx-font-weight: bold;");
        }));

        client.setOnPositionsUpdated(positions -> Platform.runLater(() -> {
            renderMaze();
            renderMinimap();
        }));

        client.setOnMessageReceived(msg -> Platform.runLater(() -> {
            if (msg.startsWith("WIN:")) {
                appendChat("🏆 " + msg.substring(4));
            } else if (msg.startsWith("TRAP:")) {
                appendChat("⚠ " + msg.substring(5));
                // Freeze player for 3 seconds
                frozen = true;
                statusLabel.setText("FROZEN — 3 seconds!");
                statusLabel.setStyle("-fx-text-fill: red; -fx-font-weight: bold;");
                new Thread(() -> {
                    try { Thread.sleep(3000); } catch (InterruptedException ignored) {}
                    Platform.runLater(() -> {
                        frozen = false;
                        statusLabel.setText("Connected — Playing");
                        statusLabel.setStyle("-fx-text-fill: lime; -fx-font-weight: bold;");
                    });
                }, "FreezeTimer").start();
            } else if (msg.startsWith("COLLECT:")) {
                appendChat("⭐ " + msg.substring(8));
            } else if (msg.startsWith("CHAT:")) {
                appendChat(msg.substring(5));
            } else if (msg.startsWith("JOIN:")) {
                appendChat("→ " + msg.substring(5));
            } else if (msg.startsWith("LEAVE:")) {
                appendChat("← " + msg.substring(6));
            } else {
                appendChat(msg);
            }
        }));

        client.setOnDisconnected(() -> Platform.runLater(() -> {
            statusLabel.setText("Disconnected");
            statusLabel.setStyle("-fx-text-fill: red; -fx-font-weight: bold;");
        }));
    }

    /** Render the full maze on the main canvas with fog-of-war. */
    public void renderMaze() {
        if (maze == null) return;
        GraphicsContext gc = mazeCanvas.getGraphicsContext2D();
        int w = maze.getWidth();
        int h = maze.getHeight();

        // Resize canvas to fit maze
        mazeCanvas.setWidth(Math.min(w * TILE_SIZE, 600));
        mazeCanvas.setHeight(Math.min(h * TILE_SIZE, 600));

        gc.clearRect(0, 0, mazeCanvas.getWidth(), mazeCanvas.getHeight());
        gc.setFill(Color.web("#0d0d1a"));
        gc.fillRect(0, 0, mazeCanvas.getWidth(), mazeCanvas.getHeight());

        int[][] grid = maze.getGrid();

        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                double px = x * TILE_SIZE;
                double py = y * TILE_SIZE;

                // Fog of war — only show tiles near the player
                if (fogOfWar) {
                    int dist = Math.abs(x - playerX) + Math.abs(y - playerY);
                    if (dist > FOG_RADIUS) {
                        gc.setFill(Color.web("#050510"));
                        gc.fillRect(px, py, TILE_SIZE, TILE_SIZE);
                        continue;
                    }
                }

                // Moving wall
                if (maze.getMovingWalls().contains(x + "," + y)) {
                    gc.setFill(maze.isMovingWallsOpen() ? Color.web("#2a2a4a") : Color.web("#8B0000"));
                    gc.fillRect(px, py, TILE_SIZE, TILE_SIZE);
                    continue;
                }

                // Wall or path
                if (grid[y][x] == 1) {
                    gc.setFill(Color.web("#16213e"));
                    gc.fillRect(px, py, TILE_SIZE, TILE_SIZE);
                    // Wall border
                    gc.setStroke(Color.web("#0f3460"));
                    gc.setLineWidth(0.5);
                    gc.strokeRect(px, py, TILE_SIZE, TILE_SIZE);
                } else {
                    gc.setFill(Color.web("#2a2a4a"));
                    gc.fillRect(px, py, TILE_SIZE, TILE_SIZE);
                }

                // Exit tile
                if (maze.isExit(x, y)) {
                    gc.setFill(Color.GOLD);
                    gc.fillRect(px + 4, py + 4, TILE_SIZE - 8, TILE_SIZE - 8);
                    gc.setFill(Color.WHITE);
                    gc.setFont(Font.font(10));
                    gc.fillText("EXIT", px + 1, py + 15);
                }

                // Collectibles
                if (maze.isCollectible(x, y)) {
                    gc.setFill(Color.YELLOW);
                    gc.fillOval(px + 7, py + 7, 10, 10);
                }

                // Traps
                if (maze.isTrap(x, y)) {
                    gc.setFill(Color.RED);
                    gc.fillPolygon(
                        new double[]{px + TILE_SIZE / 2.0, px + 2, px + TILE_SIZE - 2},
                        new double[]{py + 2, py + TILE_SIZE - 2, py + TILE_SIZE - 2},
                        3
                    );
                }
            }
        }

        // Draw all players as coloured dots
        Map<Integer, int[]> positions = client.getPlayerPositions();
        int colorIdx = 0;
        for (Map.Entry<Integer, int[]> entry : positions.entrySet()) {
            int pid = entry.getKey();
            int[] pos = entry.getValue();
            Color color = PLAYER_COLORS[pid % PLAYER_COLORS.length];

            double px = pos[0] * TILE_SIZE;
            double py = pos[1] * TILE_SIZE;

            // Glow effect
            gc.setFill(color.deriveColor(0, 1, 1, 0.3));
            gc.fillOval(px + 1, py + 1, TILE_SIZE - 2, TILE_SIZE - 2);

            // Player dot
            gc.setFill(color);
            gc.fillOval(px + 4, py + 4, TILE_SIZE - 8, TILE_SIZE - 8);

            // Player ID label
            gc.setFill(Color.WHITE);
            gc.setFont(Font.font(8));
            gc.fillText(String.valueOf(pid), px + 8, py + 15);
        }
    }

    /** Render the mini-map overlay (top-right corner). */
    public void renderMinimap() {
        if (maze == null) return;
        GraphicsContext gc = minimapCanvas.getGraphicsContext2D();
        int w = maze.getWidth();
        int h = maze.getHeight();
        double tileW = (double) MINIMAP_SIZE / w;
        double tileH = (double) MINIMAP_SIZE / h;

        gc.clearRect(0, 0, MINIMAP_SIZE, MINIMAP_SIZE);
        gc.setFill(Color.web("#000000", 0.7));
        gc.fillRect(0, 0, MINIMAP_SIZE, MINIMAP_SIZE);

        int[][] grid = maze.getGrid();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                double px = x * tileW;
                double py = y * tileH;
                if (grid[y][x] == 0) {
                    gc.setFill(Color.web("#4a4a6a"));
                    gc.fillRect(px, py, tileW, tileH);
                }
                if (maze.isExit(x, y)) {
                    gc.setFill(Color.GOLD);
                    gc.fillRect(px, py, tileW, tileH);
                }
            }
        }

        // Draw players on mini-map
        for (Map.Entry<Integer, int[]> entry : client.getPlayerPositions().entrySet()) {
            int pid = entry.getKey();
            int[] pos = entry.getValue();
            Color color = PLAYER_COLORS[pid % PLAYER_COLORS.length];
            gc.setFill(color);
            gc.fillOval(pos[0] * tileW, pos[1] * tileH, tileW + 1, tileH + 1);
        }

        // Border
        gc.setStroke(Color.web("#ffffff", 0.4));
        gc.setLineWidth(1);
        gc.strokeRect(0, 0, MINIMAP_SIZE, MINIMAP_SIZE);
    }

    /** Handle keyboard input for player movement. */
    public void handleKeyPress(KeyEvent e) {
        if (maze == null) return;
        if (frozen) return; // blocked by trap freeze

        int nx = playerX, ny = playerY;

        switch (e.getCode()) {
            case UP,    W -> ny--;
            case DOWN,  S -> ny++;
            case LEFT,  A -> nx--;
            case RIGHT, D -> nx++;
            default -> { return; }
        }

        // Client-side collision check
        if (!maze.isWall(nx, ny)) {
            playerX = nx;
            playerY = ny;
            client.sendMove(playerX, playerY);
            renderMaze();
            renderMinimap();
        }
    }

    public void showConnectDialog(Stage owner) {
        Dialog<String> dialog = new Dialog<>();
        dialog.setTitle("Connect to Server");
        dialog.setHeaderText("Enter server address");
        dialog.initOwner(owner);

        TextField hostField = new TextField("127.0.0.1");
        hostField.setPromptText("Server IP");

        VBox content = new VBox(10, new Label("Server IP:"), hostField);
        content.setPadding(new Insets(10));
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        dialog.setResultConverter(btn -> btn == ButtonType.OK ? hostField.getText() : null);

        dialog.showAndWait().ifPresent(host -> {
            statusLabel.setText("Connecting...");
            new Thread(() -> {
                try {
                    client.connect(host, 5555);
                    Platform.runLater(() -> {
                        appendChat("Connected to " + host);
                        root.requestFocus();
                    });
                } catch (IOException ex) {
                    Platform.runLater(() -> {
                        statusLabel.setText("Connection failed");
                        appendChat("Failed to connect: " + ex.getMessage());
                    });
                }
            }, "ConnectThread").start();
        });
    }

    private void sendChat() {
        String text = chatInput.getText().trim();
        if (!text.isEmpty()) {
            client.sendChat(text);
            chatInput.clear();
        }
    }

    private void appendChat(String msg) {
        chatArea.appendText(msg + "\n");
    }

    public BorderPane getRoot() { return root; }
}
