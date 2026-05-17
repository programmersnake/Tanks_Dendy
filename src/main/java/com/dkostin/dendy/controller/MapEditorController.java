package com.dkostin.dendy.controller;

import com.dkostin.dendy.map.MapParser;
import com.dkostin.dendy.model.GameConfig;
import com.dkostin.dendy.model.TileType;
import com.dkostin.dendy.render.GridRenderer;
import com.dkostin.dendy.render.TextureCache;
import com.dkostin.dendy.util.SceneManager;
import javafx.fxml.FXML;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.AnchorPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.stage.Stage;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.List;

/**
 * Controller for the map editor screen.
 * Uses GridRenderer and TextureCache instead of manual duplication.
 */
@Slf4j
public class MapEditorController {

    private static final double STROKE_WIDTH = 2;

    private final MapParser mapParser = new MapParser();
    private final GridRenderer gridRenderer = new GridRenderer();
    private final TextureCache textures = TextureCache.getInstance();

    private int activeBlockID = 0;
    private int lastTextureId = 2; // Start with EMPTY

    @FXML public AnchorPane gamePane;
    private List<Rectangle> blocks;

    @FXML
    void initialize() {
        AnchorPane innerPane = (AnchorPane) gamePane.getChildren().get(0);
        blocks = gridRenderer.createGrid(innerPane);
        initializeBlankMap();
    }

    private void initializeBlankMap() {
        for (Rectangle block : blocks) {
            block.setFill(Color.BLACK);
            block.setStroke(Color.WHITE);
            block.setId(String.valueOf(TileType.EMPTY.getId()));
        }
        activeBlockID = 0;
        blocks.get(activeBlockID).setStrokeWidth(STROKE_WIDTH);
    }

    @FXML
    public void keyPressed(KeyEvent keyEvent) {
        switch (keyEvent.getCode()) {
            case UP -> { if (activeBlockID > 14) moveSelection(-GameConfig.GRID_SIZE); }
            case DOWN -> { if (activeBlockID < 210) moveSelection(GameConfig.GRID_SIZE); }
            case LEFT -> { if (activeBlockID > 0) moveSelection(-1); }
            case RIGHT -> { if (activeBlockID < 224) moveSelection(1); }
            case SPACE -> cycleTexture();
            default -> {}
        }
    }

    private void moveSelection(int offset) {
        blocks.get(activeBlockID).setStrokeWidth(0);
        activeBlockID += offset;
        blocks.get(activeBlockID).setStrokeWidth(STROKE_WIDTH);
    }

    /**
     * Cycle through textures and apply to the active block.
     * Dramatically simplified — the old version was a 40-line switch statement.
     */
    private void cycleTexture() {
        Rectangle activeBlock = blocks.get(activeBlockID);

        if (activeBlock.getId().equals(String.valueOf(lastTextureId))) {
            lastTextureId = (lastTextureId + 1) % TileType.EDITOR_TILE_COUNT;
        }

        TileType tile = TileType.fromId(lastTextureId);
        activeBlock.setId(String.valueOf(tile.getId()));

        if (tile == TileType.EMPTY) {
            activeBlock.setVisible(false);
        } else {
            activeBlock.setVisible(true);
            activeBlock.setFill(textures.getTilePattern(tile));
        }

        log.info("New texture for Block {} is {}", activeBlockID, lastTextureId);
    }

    @FXML
    void saveMap() {
        List<String> mapToSave = new ArrayList<>();
        for (int i = 0; i < blocks.size(); i++) {
            // Hardcoded special positions (enemy spawns, player, bird)
            if (i == 0 || i == 7 || i == 14) {
                mapToSave.add(String.valueOf(TileType.SPAWN_FOR_ENEMIES.getId()));
            } else if (i == 214) {
                mapToSave.add(String.valueOf(TileType.TANK_PLAYER_UP.getId()));
            } else if (i == 217) {
                mapToSave.add(String.valueOf(TileType.BIRD.getId()));
            } else {
                mapToSave.add(blocks.get(i).getId());
            }
        }
        mapParser.saveNewMap(mapToSave);

        Stage currentStage = (Stage) gamePane.getScene().getWindow();
        SceneManager.switchScene(currentStage, "Main.fxml");
    }
}
