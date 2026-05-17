package com.dkostin.dendy.render;

import com.dkostin.dendy.model.Direction;
import com.dkostin.dendy.model.GameConfig;
import com.dkostin.dendy.model.GameMap;
import com.dkostin.dendy.model.TileType;
import javafx.scene.layout.AnchorPane;
import javafx.scene.shape.Rectangle;

import java.util.ArrayList;
import java.util.List;

/**
 * Creates and manages the visual grid of Rectangle nodes.
 * Bridges the GameMap model to JavaFX scene graph.
 */
public class GridRenderer {

    private final TextureCache textures = TextureCache.getInstance();

    /**
     * Programmatically create the 15×15 grid of Rectangle nodes.
     * Shared between GameController and MapEditorController.
     */
    public List<Rectangle> createGrid(AnchorPane parent) {
        List<Rectangle> blocks = new ArrayList<>();
        for (int row = 0; row < GameConfig.GRID_SIZE; row++) {
            for (int col = 0; col < GameConfig.GRID_SIZE; col++) {
                Rectangle block = new Rectangle(GameConfig.CELL_SIZE, GameConfig.CELL_SIZE);
                block.setLayoutX(col * GameConfig.CELL_SIZE);
                block.setLayoutY(row * GameConfig.CELL_SIZE);
                blocks.add(block);
                parent.getChildren().add(block);
            }
        }
        return blocks;
    }

    /**
     * Render a full GameMap onto the grid of Rectangle nodes.
     */
    public void renderMap(GameMap map, List<Rectangle> blocks) {
        int index = 0;
        for (int row = 0; row < GameConfig.GRID_SIZE; row++) {
            for (int col = 0; col < GameConfig.GRID_SIZE; col++) {
                TileType tile = map.getTileAt(col, row);
                renderTile(blocks.get(index), tile);
                index++;
            }
        }
    }

    /**
     * Render a single tile onto a Rectangle node.
     */
    public void renderTile(Rectangle block, TileType tile) {
        block.setId(String.valueOf(tile.getId()));
        // Reset to full cell size
        block.setWidth(GameConfig.CELL_SIZE);
        block.setHeight(GameConfig.CELL_SIZE);

        if (tile == TileType.EMPTY) {
            block.setVisible(false);
        } else {
            block.setVisible(true);
            block.setFill(textures.getTilePattern(tile));
            if (tile.isRenderOnTop()) {
                block.toFront();
            } else {
                block.toBack();
            }
        }
    }

    /**
     * Render a damaged BLOCKS tile based on remaining health and bullet direction.
     * The erosion is applied from the direction the bullet came from.
     *
     * @param block          the Rectangle node
     * @param col            grid column (for resetting layoutX)
     * @param row            grid row (for resetting layoutY)
     * @param remainingHealth 0 = fully destroyed, BRICK_MAX_HEALTH = untouched
     * @param bulletDir      direction the bullet was traveling when it hit
     */
    public void renderDamagedBlock(Rectangle block, int col, int row, int remainingHealth, Direction bulletDir) {
        if (remainingHealth <= 0) {
            // Fully destroyed
            clearTile(block);
            return;
        }

        int damageCount = GameConfig.BRICK_MAX_HEALTH - remainingHealth;
        int erosionPx = damageCount * GameConfig.BRICK_EROSION_PX;

        // Always visible while health > 0
        block.setVisible(true);
        block.setFill(textures.getTilePattern(TileType.BLOCKS));
        block.setId(String.valueOf(TileType.BLOCKS.getId()));

        // Reset to original cell position first
        double baseX = col * GameConfig.CELL_SIZE;
        double baseY = row * GameConfig.CELL_SIZE;

        // Apply erosion from the bullet's incoming direction
        switch (bulletDir) {
            case UP -> {
                // Bullet came from below, erode from bottom
                block.setLayoutX(baseX);
                block.setLayoutY(baseY);
                block.setWidth(GameConfig.CELL_SIZE);
                block.setHeight(GameConfig.CELL_SIZE - erosionPx);
            }
            case DOWN -> {
                // Bullet came from above, erode from top
                block.setLayoutX(baseX);
                block.setLayoutY(baseY + erosionPx);
                block.setWidth(GameConfig.CELL_SIZE);
                block.setHeight(GameConfig.CELL_SIZE - erosionPx);
            }
            case LEFT -> {
                // Bullet came from right, erode from right
                block.setLayoutX(baseX);
                block.setLayoutY(baseY);
                block.setWidth(GameConfig.CELL_SIZE - erosionPx);
                block.setHeight(GameConfig.CELL_SIZE);
            }
            case RIGHT -> {
                // Bullet came from left, erode from left
                block.setLayoutX(baseX + erosionPx);
                block.setLayoutY(baseY);
                block.setWidth(GameConfig.CELL_SIZE - erosionPx);
                block.setHeight(GameConfig.CELL_SIZE);
            }
        }
    }

    /**
     * Clear a tile (fully destroyed).
     */
    public void clearTile(Rectangle block) {
        block.setVisible(false);
        block.setId(String.valueOf(TileType.EMPTY.getId()));
    }
}
