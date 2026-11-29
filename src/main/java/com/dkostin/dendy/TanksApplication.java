package com.dkostin.dendy;

import com.dkostin.dendy.util.SceneManager;
import javafx.application.Application;
import javafx.stage.Stage;

/**
 * Single JavaFX Application entry point for Tanks Dendy.
 * Uses the primary Stage provided by the JavaFX runtime.
 */
public class TanksApplication extends Application {

    @Override
    public void start(Stage primaryStage) throws Exception {
        SceneManager.initializePrimaryStage(primaryStage, "Main.fxml");
    }

    public static void main(String[] args) {
        launch(args);
    }
}
