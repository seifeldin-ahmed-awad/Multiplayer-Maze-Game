package com.maze.client;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;

/**
 * MazeApp — JavaFX entry point for the Multiplayer Maze Explorer client.
 */
public class MazeApp extends Application {

    private GameClient client;
    private MazeView mazeView;

    @Override
    public void start(Stage primaryStage) {
        client = new GameClient();
        mazeView = new MazeView(client);

        BorderPane root = new BorderPane();
        root.setCenter(mazeView.getRoot());

        Scene scene = new Scene(root, 900, 700);
        scene.getStylesheets().add(getClass().getResource("/style.css").toExternalForm());

        // Keyboard input — request focus on root so keys always work
        scene.setOnKeyPressed(e -> {
            mazeView.handleKeyPress(e);
            e.consume();
        });

        // Force focus to root whenever user clicks anywhere on the window
        root.setOnMouseClicked(e -> root.requestFocus());

        primaryStage.setTitle("Multiplayer Maze Explorer");
        primaryStage.setScene(scene);
        primaryStage.setOnCloseRequest(e -> {
            client.disconnect();
            Platform.exit();
        });
        primaryStage.show();

        // Request focus on root after showing
        root.requestFocus();

        // Connect to server
        mazeView.showConnectDialog(primaryStage);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
