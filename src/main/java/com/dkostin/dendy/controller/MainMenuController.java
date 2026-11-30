package com.dkostin.dendy.controller;

import com.dkostin.dendy.engine.EnemyManager;
import com.dkostin.dendy.map.MapParser;
import com.dkostin.dendy.map.MapShareCodec;
import com.dkostin.dendy.model.*;
import com.dkostin.dendy.render.PixelArtSpriteFactory;
import com.dkostin.dendy.render.TitleBannerRenderer;
import com.dkostin.dendy.util.SceneManager;
import javafx.fxml.FXML;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.Clipboard;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import lombok.extern.slf4j.Slf4j;

import java.util.List;

/**
 * Controller for the main menu and two-track Stage Selector ({@link MapTrack#CAMPAIGN}
 * with 30 built-in stages vs. {@link MapTrack#CUSTOM} user-authored maps).
 */
@Slf4j
public class MainMenuController {

    private static final String[] CAMPAIGN_WORLD_NAMES = {
        "World 1: Bricklands",
        "World 2: River Bridges",
        "World 3: Deep Jungle",
        "World 4: Glacier Drift",
        "World 5: Steel Citadel",
        "World 6: Grand Finale"
    };

    private enum MenuOption {
        ONE_PLAYER,
        TWO_PLAYERS,
        CONSTRUCTION;

        MenuOption previous() {
            MenuOption[] vals = values();
            return vals[(ordinal() - 1 + vals.length) % vals.length];
        }

        MenuOption next() {
            MenuOption[] vals = values();
            return vals[(ordinal() + 1) % vals.length];
        }
    }

    private final MapParser mapParser = new MapParser();

    private MenuOption selectedOption = MenuOption.ONE_PLAYER;
    private GameMode selectedGameMode = GameMode.SINGLE_PLAYER;
    private MapTrack activeTrack = MapTrack.CAMPAIGN;
    private List<Integer> trackLevels = List.of();
    private int selectedIndexInList = 0;
    private boolean levelPickerOpen = false;

    @FXML private AnchorPane mainPane;
    @FXML private Canvas titleBannerCanvas;
    @FXML private Label highScoreMenuLabel;
    @FXML private HBox menuRow1P;
    @FXML private HBox menuRow2P;
    @FXML private HBox menuRowConstruction;
    @FXML private ImageView select1Player1;
    @FXML private ImageView select2Player2;
    @FXML private ImageView select3Player3;
    @FXML private Label menuLabel1P;
    @FXML private Label menuLabel2P;
    @FXML private Label menuLabelConstruction;
    @FXML private Label menuStatusLabel;

    @FXML private VBox selectTheMap;
    @FXML private Label pickerModeTitleLabel;
    @FXML private Button campaignTrackBtn;
    @FXML private Button customTrackBtn;
    @FXML private Button prevLevelBtn;
    @FXML private Button nextLevelBtn;
    @FXML private Label labelNeedLVL;
    @FXML private Label levelSourceLabel;
    @FXML private Button startStageBtn;
    @FXML private Button editStageBtn;
    @FXML private Button deleteLevelBtn;
    @FXML private Label pickerFeedbackLabel;

    @FXML
    public void initialize() {
        TitleBannerRenderer.render(titleBannerCanvas);

        Image goldCursor = PixelArtSpriteFactory.createPlayerTank(
            Color.web("#f4a226"), Color.web("#ffe169"), Color.web("#8c510a"), 2, Direction.RIGHT
        );
        Image coopCursor = PixelArtSpriteFactory.createPlayerTank(
            Color.web("#40916c"), Color.web("#95d5b2"), Color.web("#1b4332"), 2, Direction.RIGHT
        );
        select1Player1.setImage(goldCursor);
        select2Player2.setImage(coopCursor);
        select3Player3.setImage(goldCursor);

        applyMenuSelection(MenuOption.ONE_PLAYER);
        highScoreMenuLabel.setText(String.format("HI-SCORE  %04d", mapParser.loadHighScore()));
    }

    /** Allows returning from Map Editor directly into the Custom Maps selector tab. */
    public void openCustomTrackAfterSave(int savedCustomIndex) {
        this.activeTrack = MapTrack.CUSTOM;
        openLevelPicker(GameMode.SINGLE_PLAYER);
        int pos = trackLevels.indexOf(savedCustomIndex);
        if (pos >= 0) {
            selectedIndexInList = pos;
            updateLevelPickerUi();
        }
        pickerFeedbackLabel.setText(
            String.format("Saved Custom Map %02d! Press Enter to play or N to build another.", savedCustomIndex + 1)
        );
    }

    @FXML
    void onToggleFullScreen() {
        Stage stage = (Stage) mainPane.getScene().getWindow();
        SceneManager.toggleFullScreen(stage);
        mainPane.requestFocus();
    }

    @FXML
    void player1MouseClicked(MouseEvent event) {
        openLevelPicker(GameMode.SINGLE_PLAYER);
    }

    @FXML
    void player2MouseClicked(MouseEvent event) {
        openLevelPicker(GameMode.TWO_PLAYERS);
    }

    @FXML
    void constructionMouseClicked(MouseEvent event) {
        onCreateNewCustomMap();
    }

    @FXML
    void player1MouseEntered(MouseEvent event) {
        applyMenuSelection(MenuOption.ONE_PLAYER);
    }

    @FXML
    void player2MouseEntered(MouseEvent event) {
        applyMenuSelection(MenuOption.TWO_PLAYERS);
    }

    @FXML
    void constructionMouseEntered(MouseEvent event) {
        applyMenuSelection(MenuOption.CONSTRUCTION);
    }

    @FXML
    void onSelectCampaignTrack() {
        switchTrack(MapTrack.CAMPAIGN);
        mainPane.requestFocus();
    }

    @FXML
    void onSelectCustomTrack() {
        switchTrack(MapTrack.CUSTOM);
        mainPane.requestFocus();
    }

    private void switchTrack(MapTrack track) {
        this.activeTrack = track;
        this.trackLevels = mapParser.getLevels(track);
        if (track.isCampaign() && !trackLevels.isEmpty()) {
            int latestUnlocked = mapParser.loadHighestUnlockedCampaignStage();
            int pos = trackLevels.indexOf(latestUnlocked);
            this.selectedIndexInList = pos >= 0 ? pos : 0;
        } else {
            this.selectedIndexInList = 0;
        }
        updateLevelPickerUi();
    }

    @FXML
    void onPreviousLevel() {
        if (selectedIndexInList > 0) {
            selectedIndexInList--;
            updateLevelPickerUi();
        }
        mainPane.requestFocus();
    }

    @FXML
    void onNextLevel() {
        if (selectedIndexInList < trackLevels.size() - 1) {
            selectedIndexInList++;
            updateLevelPickerUi();
        }
        mainPane.requestFocus();
    }

    @FXML
    void onStartSelectedLevel() {
        if (trackLevels.isEmpty()) {
            return;
        }
        int idx = trackLevels.get(selectedIndexInList);
        if (activeTrack.isCampaign() && !mapParser.isCampaignStageUnlocked(idx)) {
            int highest = mapParser.loadHighestUnlockedCampaignStage();
            pickerFeedbackLabel.setText(
                String.format("🔒 STAGE %02d is locked! Clear STAGE %02d first to unlock.", idx + 1, highest + 1)
            );
            return;
        }
        LevelRef ref = new LevelRef(activeTrack, idx);
        GameMode mode = selectedGameMode;
        levelPickerOpen = false;

        Stage stage = (Stage) mainPane.getScene().getWindow();
        SceneManager.<GameController>switchScene(
            stage,
            "GameRootParent.fxml",
            controller -> controller.startLevelWithProgress(ref, CampaignProgress.fresh(mode))
        );
    }

    @FXML
    void onEditSelectedLevel() {
        if (trackLevels.isEmpty()) {
            onCreateNewCustomMap();
            return;
        }
        int idx = trackLevels.get(selectedIndexInList);
        if (activeTrack.isCampaign() && !mapParser.isCampaignStageUnlocked(idx)) {
            int highest = mapParser.loadHighestUnlockedCampaignStage();
            pickerFeedbackLabel.setText(
                String.format("🔒 Unlock STAGE %02d first (current checkpoint: STAGE %02d).", idx + 1, highest + 1)
            );
            return;
        }
        LevelRef ref = new LevelRef(activeTrack, idx);
        levelPickerOpen = false;

        Stage stage = (Stage) mainPane.getScene().getWindow();
        SceneManager.<MapEditorController>switchScene(
            stage,
            "ConstructMap.fxml",
            editor -> editor.loadLevelIntoEditor(ref)
        );
    }

    @FXML
    void onDeleteSelectedLevel() {
        if (!activeTrack.isCustom() || trackLevels.isEmpty()) {
            return;
        }
        int deletedCustomIdx = trackLevels.get(selectedIndexInList);
        mapParser.deleteCustomMap(deletedCustomIdx);

        trackLevels = mapParser.getCustomLevels();
        selectedIndexInList = Math.clamp(selectedIndexInList, 0, Math.max(0, trackLevels.size() - 1));
        updateLevelPickerUi();
        pickerFeedbackLabel.setText(
            String.format("Deleted Custom Map %02d — shifted remaining custom maps down (%d left)",
                deletedCustomIdx + 1, trackLevels.size())
        );
        mainPane.requestFocus();
    }

    @FXML
    void onCreateNewCustomMap() {
        levelPickerOpen = false;
        Stage stage = (Stage) mainPane.getScene().getWindow();
        SceneManager.switchScene(stage, "ConstructMap.fxml");
    }

    @FXML
    void onImportStageCodeFromPicker() {
        try {
            String clip = Clipboard.getSystemClipboard().getString();
            GameMap imported = MapShareCodec.decode(clip);
            int savedIdx = mapParser.saveCustomMap(imported);
            this.activeTrack = MapTrack.CUSTOM;
            this.trackLevels = mapParser.getCustomLevels();
            int pos = trackLevels.indexOf(savedIdx);
            this.selectedIndexInList = pos >= 0 ? pos : 0;
            updateLevelPickerUi();
            pickerFeedbackLabel.setText(
                String.format("Imported %s stage code as CUSTOM %02d! Press Enter to play.",
                    imported.getMapSize().getDisplayName(), savedIdx + 1)
            );
        } catch (IllegalArgumentException e) {
            pickerFeedbackLabel.setText("Import failed: " + e.getMessage());
        }
        mainPane.requestFocus();
    }

    @FXML
    void onCancelLevelSelect() {
        levelPickerOpen = false;
        selectTheMap.setVisible(false);
        mainPane.requestFocus();
    }

    @FXML
    public void keyPressed(KeyEvent event) {
        if (levelPickerOpen) {
            switch (event.getCode()) {
                case TAB -> switchTrack(activeTrack.isCampaign() ? MapTrack.CUSTOM : MapTrack.CAMPAIGN);
                case LEFT, A -> onPreviousLevel();
                case RIGHT, D -> onNextLevel();
                case ENTER, SPACE -> {
                    if (!trackLevels.isEmpty()) onStartSelectedLevel();
                    else onCreateNewCustomMap();
                }
                case E -> onEditSelectedLevel();
                case N -> onCreateNewCustomMap();
                case V -> onImportStageCodeFromPicker();
                case DELETE, BACK_SPACE -> {
                    if (activeTrack.isCustom() && !trackLevels.isEmpty()) {
                        onDeleteSelectedLevel();
                    }
                }
                case ESCAPE -> onCancelLevelSelect();
                default -> {}
            }
            event.consume();
            return;
        }

        switch (event.getCode()) {
            case UP, W -> applyMenuSelection(selectedOption.previous());
            case DOWN, S -> applyMenuSelection(selectedOption.next());
            case ENTER, SPACE -> activateSelectedOption();
            default -> {}
        }
        event.consume();
    }

    private void activateSelectedOption() {
        switch (selectedOption) {
            case ONE_PLAYER -> openLevelPicker(GameMode.SINGLE_PLAYER);
            case TWO_PLAYERS -> openLevelPicker(GameMode.TWO_PLAYERS);
            case CONSTRUCTION -> onCreateNewCustomMap();
        }
    }

    private void openLevelPicker(GameMode mode) {
        this.selectedGameMode = mode;
        this.trackLevels = mapParser.getLevels(activeTrack);
        if (activeTrack.isCampaign() && !trackLevels.isEmpty()) {
            int latestUnlocked = mapParser.loadHighestUnlockedCampaignStage();
            int pos = trackLevels.indexOf(latestUnlocked);
            this.selectedIndexInList = pos >= 0
                ? pos
                : Math.clamp(selectedIndexInList, 0, Math.max(0, trackLevels.size() - 1));
        } else {
            this.selectedIndexInList = Math.clamp(selectedIndexInList, 0, Math.max(0, trackLevels.size() - 1));
        }
        this.levelPickerOpen = true;

        pickerModeTitleLabel.setText(
            mode.isTwoPlayer() ? "2 PLAYER CO-OP — SELECT STAGE" : "1 PLAYER — SELECT STAGE"
        );
        pickerFeedbackLabel.setText(
            "Tab: Switch Campaign / Custom  |  Left/Right: Stage  |  Enter: Play  |  N: New Map"
        );
        updateLevelPickerUi();
        selectTheMap.setVisible(true);
    }

    private void updateLevelPickerUi() {
        int campaignCount = mapParser.getCampaignMapsCount();
        int customCount = mapParser.getCustomMapsCount();
        int highestUnlocked = mapParser.loadHighestUnlockedCampaignStage();
        int unlockedCount = campaignCount == 0 ? 0 : Math.min(campaignCount, highestUnlocked + 1);

        campaignTrackBtn.setText("CAMPAIGN (" + unlockedCount + "/" + campaignCount + ")");
        customTrackBtn.setText("CUSTOM MAPS (" + customCount + ")");
        styleTabButton(campaignTrackBtn, activeTrack.isCampaign());
        styleTabButton(customTrackBtn, activeTrack.isCustom());

        if (trackLevels.isEmpty()) {
            labelNeedLVL.setText("NO MAPS");
            levelSourceLabel.setText("Click '+ NEW CUSTOM MAP (N)' to create one!");
            startStageBtn.setDisable(true);
            editStageBtn.setDisable(true);
            deleteLevelBtn.setVisible(false);
            deleteLevelBtn.setManaged(false);
            prevLevelBtn.setDisable(true);
            nextLevelBtn.setDisable(true);
            return;
        }

        prevLevelBtn.setDisable(selectedIndexInList <= 0);
        nextLevelBtn.setDisable(selectedIndexInList >= trackLevels.size() - 1);

        int idx = trackLevels.get(selectedIndexInList);
        LevelRef ref = new LevelRef(activeTrack, idx);

        String sizeText;
        try {
            sizeText = mapParser.peekMapSize(ref).getDisplayName();
        } catch (Exception e) {
            sizeText = "Unknown Size";
        }

        String bossSuffix = EnemyManager.isBossStage(idx) ? "  •  ★ BOSS" : "";
        if (activeTrack.isCampaign()) {
            boolean unlocked = idx <= highestUnlocked;
            String worldName = CAMPAIGN_WORLD_NAMES[Math.min(idx / 5, CAMPAIGN_WORLD_NAMES.length - 1)];

            if (unlocked) {
                labelNeedLVL.setText(ref.shortLabel());
                labelNeedLVL.setStyle("-fx-text-fill: #ffffff; -fx-font-family: 'Monospaced'; -fx-font-size: 40px; -fx-font-weight: bold;");
                levelSourceLabel.setText(worldName + "  •  " + sizeText + bossSuffix);
                levelSourceLabel.setStyle("-fx-text-fill: #64dfdf; -fx-font-family: 'Monospaced'; -fx-font-size: 13px; -fx-font-weight: bold;");
                startStageBtn.setText("START (Enter)");
                startStageBtn.setDisable(false);
                editStageBtn.setText("CLONE TO EDITOR (E)");
                editStageBtn.setDisable(false);
            } else {
                labelNeedLVL.setText("🔒 " + ref.shortLabel());
                labelNeedLVL.setStyle("-fx-text-fill: #8d99ae; -fx-font-family: 'Monospaced'; -fx-font-size: 38px; -fx-font-weight: bold;");
                levelSourceLabel.setText(
                    String.format("LOCKED — Clear STAGE %02d first  •  %s", highestUnlocked + 1, worldName)
                );
                levelSourceLabel.setStyle("-fx-text-fill: #ff7b54; -fx-font-family: 'Monospaced'; -fx-font-size: 13px; -fx-font-weight: bold;");
                startStageBtn.setText("LOCKED");
                startStageBtn.setDisable(true);
                editStageBtn.setText("CLONE TO EDITOR (E)");
                editStageBtn.setDisable(true);
            }
            deleteLevelBtn.setVisible(false);
            deleteLevelBtn.setManaged(false);
        } else {
            labelNeedLVL.setText(ref.shortLabel());
            labelNeedLVL.setStyle("-fx-text-fill: #ffffff; -fx-font-family: 'Monospaced'; -fx-font-size: 40px; -fx-font-weight: bold;");
            levelSourceLabel.setText(
                "User Custom (" + (selectedIndexInList + 1) + "/" + trackLevels.size() + ")  •  " + sizeText + bossSuffix
            );
            levelSourceLabel.setStyle("-fx-text-fill: #64dfdf; -fx-font-family: 'Monospaced'; -fx-font-size: 13px; -fx-font-weight: bold;");
            startStageBtn.setText("START (Enter)");
            startStageBtn.setDisable(false);
            editStageBtn.setText("EDIT MAP (E)");
            editStageBtn.setDisable(false);
            deleteLevelBtn.setVisible(true);
            deleteLevelBtn.setManaged(true);
            deleteLevelBtn.setDisable(false);
        }
    }

    private static void styleTabButton(Button btn, boolean active) {
        if (active) {
            btn.setStyle(
                "-fx-background-color: #ffcc00; -fx-text-fill: #111111; -fx-font-family: 'Monospaced'; -fx-font-size: 14px; -fx-font-weight: bold; -fx-padding: 8 22;"
            );
        } else {
            btn.setStyle(
                "-fx-background-color: #2f3542; -fx-text-fill: #cccccc; -fx-font-family: 'Monospaced'; -fx-font-size: 14px; -fx-font-weight: bold; -fx-padding: 8 22;"
            );
        }
    }

    private void applyMenuSelection(MenuOption option) {
        this.selectedOption = option;
        select1Player1.setOpacity(option == MenuOption.ONE_PLAYER ? 1.0 : 0.0);
        select2Player2.setOpacity(option == MenuOption.TWO_PLAYERS ? 1.0 : 0.0);
        select3Player3.setOpacity(option == MenuOption.CONSTRUCTION ? 1.0 : 0.0);

        styleMenuLabel(menuLabel1P, option == MenuOption.ONE_PLAYER);
        styleMenuLabel(menuLabel2P, option == MenuOption.TWO_PLAYERS);
        styleMenuLabel(menuLabelConstruction, option == MenuOption.CONSTRUCTION);

        menuStatusLabel.setText(switch (option) {
            case ONE_PLAYER -> "1P: 30 Campaign Stages + Custom Maps  |  F11: Fullscreen";
            case TWO_PLAYERS -> "2P Co-op: P1 WASD+Space  |  P2 Arrows+Enter  |  F11: Fullscreen";
            case CONSTRUCTION -> "Map Editor: Build & Share 13x13, 15x15, or 19x19 Custom Maps";
        });
    }

    private static void styleMenuLabel(Label label, boolean selected) {
        if (label == null) {
            return;
        }
        String color = selected ? "#ffcc00" : "#f8f9fa";
        label.setStyle(
            "-fx-text-fill: " + color + "; -fx-font-family: 'Monospaced'; -fx-font-size: 24px; -fx-font-weight: bold;"
        );
    }
}
