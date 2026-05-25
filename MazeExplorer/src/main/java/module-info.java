module com.maze {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.sql;

    opens com.maze.client to javafx.fxml;
    opens com.maze.model  to javafx.fxml;

    exports com.maze.client;
    exports com.maze.server;
    exports com.maze.model;
    exports com.maze.database;
}
