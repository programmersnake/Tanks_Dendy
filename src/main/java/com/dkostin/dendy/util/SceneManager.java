package com.dkostin.dendy.util;

import com.dkostin.dendy.model.GameConfig;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;

/**
 * Centralized scene/stage transition manager.
 * Replaces 5 copy-pasted FXMLLoader → Stage → Scene → show() blocks.
 */
@Slf4j
public final class SceneManager {

    private SceneManager() {} // Utility class

    /**
     * Load an FXML file and show it in a new Stage, closing the current one.
     */
    public static void switchScene(Stage currentStage, String fxmlPath) {
        try {
            if (currentStage != null) {
                currentStage.close();
            }

            FXMLLoader loader = new FXMLLoader();
            Parent root = FXMLLoader.load(
                loader.getClassLoader().getResource(fxmlPath)
            );

            Stage newStage = new Stage();
            newStage.setTitle(GameConfig.WINDOW_TITLE);
            newStage.setScene(new Scene(root));
            newStage.setResizable(false);
            newStage.show();
        } catch (IOException e) {
            log.error("Failed to switch scene to: {}", fxmlPath, e);
        }
    }

    /**
     * Open an FXML file in a fresh Stage (used at application startup).
     */
    public static Stage openInitialScene(String fxmlPath) throws IOException {
        FXMLLoader loader = new FXMLLoader();
        Parent root = FXMLLoader.load(
            loader.getClassLoader().getResource(fxmlPath)
        );

        Stage stage = new Stage();
        stage.setTitle(GameConfig.WINDOW_TITLE);
        stage.setScene(new Scene(root));
        stage.setResizable(false);
        return stage;
    }
}
