package com.dkostin.dendy;

import com.dkostin.dendy.util.SceneManager;
import javafx.application.Application;
import javafx.stage.Stage;

/**
 * The single Application entry point for Tanks Dendy.
 * Previously there were 3 classes extending Application — now there is exactly 1.
 */
public class TanksApplication extends Application {

    @Override
    public void start(Stage stage) throws Exception {
        stage = SceneManager.openInitialScene("Main.fxml");
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
