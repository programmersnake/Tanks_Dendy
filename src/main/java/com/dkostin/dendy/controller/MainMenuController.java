package com.dkostin.dendy.controller;

import com.dkostin.dendy.map.MapParser;
import com.dkostin.dendy.util.SceneManager;
import javafx.fxml.FXML;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.AnchorPane;
import javafx.stage.Stage;
import lombok.extern.slf4j.Slf4j;

/**
 * Controller for the main menu screen.
 * Thin wiring layer — delegates to SceneManager for transitions.
 */
@Slf4j
public class MainMenuController {

    private int selectedMode = 1;
    private int allAvailableLevels;
    private int changedLevelNumber;
    private boolean isOpenSelectLevelPane;

    private final MapParser mapParser = new MapParser();

    public ImageView select1Player1;
    public ImageView select2Player2;
    public ImageView select3Player3;

    @FXML private AnchorPane mainPane;
    @FXML private ImageView player1Btn;
    @FXML private ImageView player2Btn;
    @FXML private ImageView player3;
    @FXML private AnchorPane selectTheMap;
    @FXML private Label labelNeedLVL;

    @FXML
    void constructionMouseClicked(MouseEvent event) {
        Stage currentStage = (Stage) select1Player1.getScene().getWindow();
        SceneManager.switchScene(currentStage, "ConstructMap.fxml");
    }

    @FXML
    void player1MouseClicked(MouseEvent event) {
        isOpenSelectLevelPane = true;
        allAvailableLevels = mapParser.getAvailableMapsCount();
        selectTheMap.setVisible(true);
        log.info("All available maps: {}", allAvailableLevels);
    }

    @FXML
    void player2MouseClicked(MouseEvent event) {
        // Future: 2-player mode
    }

    @FXML
    public void selectModeVoid(int selectedMode, boolean firstPlayer, boolean secondPlayer, boolean thirdPlayer) {
        this.selectedMode = selectedMode;
        select1Player1.setVisible(firstPlayer);
        select2Player2.setVisible(secondPlayer);
        select3Player3.setVisible(thirdPlayer);
    }

    @FXML
    void player1MouseEntered(MouseEvent event) {
        selectModeVoid(1, true, false, false);
    }

    @FXML
    void player2MouseEntered(MouseEvent event) {
        selectModeVoid(2, false, true, false);
    }

    @FXML
    void constructionMouseEntered(MouseEvent event) {
        selectModeVoid(3, false, false, true);
    }

    @FXML
    public void keyPressed(KeyEvent keyEvent) {
        KeyCode code = keyEvent.getCode();

        switch (code) {
            case UP -> {
                if (selectedMode == 1) selectModeVoid(3, false, false, true);
                else if (selectedMode == 2) selectModeVoid(1, true, false, false);
                else if (selectedMode == 3) selectModeVoid(2, false, true, false);
            }
            case DOWN -> {
                if (selectedMode == 1) selectModeVoid(2, false, true, false);
                else if (selectedMode == 2) selectModeVoid(3, false, false, true);
                else if (selectedMode == 3) selectModeVoid(1, true, false, false);
            }
            case LEFT -> {
                if (changedLevelNumber > 0) {
                    changedLevelNumber--;
                    labelNeedLVL.setText(String.valueOf(changedLevelNumber));
                }
            }
            case RIGHT -> {
                if (changedLevelNumber < allAvailableLevels) {
                    changedLevelNumber++;
                    labelNeedLVL.setText(String.valueOf(changedLevelNumber));
                }
            }
            case ENTER -> {
                if (isOpenSelectLevelPane) {
                    GameController.selectedMapLvl = changedLevelNumber;
                    isOpenSelectLevelPane = false;
                    Stage currentStage = (Stage) select1Player1.getScene().getWindow();
                    SceneManager.switchScene(currentStage, "GameRootParent.fxml");
                } else if (selectedMode == 1) {
                    player1MouseClicked(null);
                } else if (selectedMode == 3) {
                    Stage currentStage = (Stage) select1Player1.getScene().getWindow();
                    SceneManager.switchScene(currentStage, "ConstructMap.fxml");
                }
            }
            default -> {}
        }
    }
}
