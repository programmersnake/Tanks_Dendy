package com.dkostin.dendy.render;

import com.dkostin.dendy.model.GameConfig;
import com.dkostin.dendy.model.GameMap;
import com.dkostin.dendy.model.GridPos;
import com.dkostin.dendy.model.TileType;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;

import java.util.ArrayList;
import java.util.List;

/**
 * Renders Small (13x13), Medium (15x15), and Large (19x19) maps onto pixel-art {@link Canvas}
 * layers:
 * - {@link TileType#SPAWN_FOR_ENEMIES} is invisible during gameplay (warp stars only appear
 *   while a tank is actively materializing!) yet visible in the Map Editor.
 * - {@link TileType#BLOCKS} crops sub-bricks along mortar lines.
 * - {@link TileType#BRIDGE} shows crack overlays as it takes damage before collapsing into water.
 * - {@link TileType#WATER} supports 2-frame shimmer animation.
 */
public class GridRenderer {

    private static final Color FRACTURE_SHADE = Color.rgb(22, 10, 4, 0.75);
    private static final Color BRIDGE_CRACK = Color.rgb(18, 12, 6, 0.85);
    private static final Color CRATER_OUTER = Color.web("#2a1a12");
    private static final Color CRATER_INNER = Color.web("#140d09");

    private final TextureCache textures = TextureCache.getInstance();

    public List<Rectangle> createGrid(Pane parent) {
        return createGrid(parent, GameConfig.GRID_SIZE);
    }

    public List<Rectangle> createGrid(Pane parent, int gridSize) {
        parent.getChildren().clear();
        List<Rectangle> blocks = new ArrayList<>(gridSize * gridSize);
        for (int row = 0; row < gridSize; row++) {
            for (int col = 0; col < gridSize; col++) {
                Rectangle block = new Rectangle(GameConfig.CELL_SIZE, GameConfig.CELL_SIZE);
                block.setLayoutX(col * GameConfig.CELL_SIZE);
                block.setLayoutY(row * GameConfig.CELL_SIZE);
                blocks.add(block);
                parent.getChildren().add(block);
            }
        }
        return blocks;
    }

    public Canvas renderLayeredMapToCanvas(GameMap map, Pane groundLayer, Pane canopyLayer) {
        groundLayer.getChildren().clear();
        canopyLayer.getChildren().clear();

        int mapPixels = map.getPixelSize();
        int gridSize = map.getGridSize();

        Canvas groundCanvas = new Canvas(mapPixels, mapPixels);
        Canvas canopyCanvas = new Canvas(mapPixels, mapPixels);
        canopyCanvas.setMouseTransparent(true);

        GraphicsContext groundGc = groundCanvas.getGraphicsContext2D();
        GraphicsContext canopyGc = canopyCanvas.getGraphicsContext2D();
        groundGc.setImageSmoothing(false);
        canopyGc.setImageSmoothing(false);

        for (int row = 0; row < gridSize; row++) {
            for (int col = 0; col < gridSize; col++) {
                TileType tile = map.getTileAt(col, row);
                if (tile.isRenderOnTop()) {
                    drawFullTile(canopyGc, textures.getTileImage(tile), col, row);
                } else {
                    redrawGroundCell(groundCanvas, map, col, row, 0);
                }
            }
        }

        groundLayer.getChildren().add(groundCanvas);
        canopyLayer.getChildren().add(canopyCanvas);
        return groundCanvas;
    }

    public void redrawGroundCell(Canvas groundCanvas, GameMap map, int col, int row) {
        redrawGroundCell(groundCanvas, map, col, row, 0);
    }

    public void redrawGroundCell(
            Canvas groundCanvas, GameMap map, int col, int row, int waterAnimFrame) {
        GraphicsContext gc = groundCanvas.getGraphicsContext2D();
        gc.setImageSmoothing(false);

        double cellX = col * GameConfig.CELL_SIZE;
        double cellY = row * GameConfig.CELL_SIZE;
        gc.clearRect(cellX, cellY, GameConfig.CELL_SIZE, GameConfig.CELL_SIZE);

        TileType tile = map.getTileAt(col, row);
        // Spawn markers are invisible ground during gameplay (portal VFX shows only while spawning!)
        if (tile == TileType.EMPTY || tile == TileType.SPAWN_FOR_ENEMIES) {
            if (map.isBaseDestroyed() && new GridPos(col, row).equals(map.getBasePos())) {
                drawDestroyedBaseCrater(gc, cellX, cellY);
            }
            return;
        }

        if (tile.isRenderOnTop()) {
            return;
        }

        switch (tile) {
            case BLOCKS -> drawCroppedBrickCell(gc, map, col, row, cellX, cellY);
            case WATER -> drawFullTile(gc, textures.getWaterTileFrame(waterAnimFrame), col, row);
            case BRIDGE -> {
                drawFullTile(gc, textures.getTileImage(TileType.BRIDGE), col, row);
                drawBridgeDamageCracks(gc, map.getHealthAt(col, row), cellX, cellY);
            }
            default -> drawFullTile(gc, textures.getTileImage(tile), col, row);
        }
    }

    /**
     * Animate all {@link TileType#WATER} cells on the ground canvas to the given shimmer frame.
     */
    public void refreshAnimatedWaterCells(Canvas groundCanvas, GameMap map, int waterFrame) {
        int n = map.getGridSize();
        for (int row = 0; row < n; row++) {
            for (int col = 0; col < n; col++) {
                if (map.getTileAt(col, row) == TileType.WATER) {
                    redrawGroundCell(groundCanvas, map, col, row, waterFrame);
                }
            }
        }
    }

    private static void drawBridgeDamageCracks(
            GraphicsContext gc, int remainingHp, double cellX, double cellY) {
        if (remainingHp >= GameConfig.BRIDGE_MAX_HEALTH || remainingHp <= 0) {
            return;
        }
        gc.setStroke(BRIDGE_CRACK);
        gc.setLineWidth(2.0);
        // Crack 1
        gc.strokeLine(cellX + 8, cellY + 6, cellX + 22, cellY + 20);
        gc.strokeLine(cellX + 22, cellY + 20, cellX + 16, cellY + 34);
        if (remainingHp == 1) {
            // Heavy structural fracture on final HP!
            gc.strokeLine(cellX + 31, cellY + 5, cellX + 19, cellY + 22);
            gc.strokeLine(cellX + 19, cellY + 22, cellX + 29, cellY + 36);
        }
    }

    private void drawCroppedBrickCell(
            GraphicsContext gc, GameMap map, int col, int row, double cellX, double cellY) {
        int mask = map.getBrickSubMask(col, row);
        if (mask == 0) {
            return;
        }

        Image brickImg = textures.getTileImage(TileType.BLOCKS);
        if (mask == GameMap.FULL_BRICK_MASK) {
            gc.drawImage(brickImg, cellX, cellY, GameConfig.CELL_SIZE, GameConfig.CELL_SIZE);
            return;
        }

        int n = GameConfig.BRICK_SUBGRID;
        int subPx = GameConfig.BRICK_SUBCELL_PX;
        double srcSubW = brickImg.getWidth() / n;
        double srcSubH = brickImg.getHeight() / n;

        for (int sr = 0; sr < n; sr++) {
            for (int sc = 0; sc < n; sc++) {
                if (!map.hasSubBrick(col, row, sc, sr)) {
                    continue;
                }

                double sx = sc * srcSubW;
                double sy = sr * srcSubH;
                double dx = cellX + sc * subPx;
                double dy = cellY + sr * subPx;

                gc.drawImage(brickImg, sx, sy, srcSubW, srcSubH, dx, dy, subPx, subPx);

                gc.setFill(FRACTURE_SHADE);
                if (sr > 0 && !map.hasSubBrick(col, row, sc, sr - 1)) {
                    gc.fillRect(dx, dy, subPx, 1.5);
                }
                if (sr < n - 1 && !map.hasSubBrick(col, row, sc, sr + 1)) {
                    gc.fillRect(dx, dy + subPx - 1.5, subPx, 1.5);
                }
                if (sc > 0 && !map.hasSubBrick(col, row, sc - 1, sr)) {
                    gc.fillRect(dx, dy, 1.5, subPx);
                }
                if (sc < n - 1 && !map.hasSubBrick(col, row, sc + 1, sr)) {
                    gc.fillRect(dx + subPx - 1.5, dy, 1.5, subPx);
                }
            }
        }
    }

    private static void drawFullTile(GraphicsContext gc, Image img, int col, int row) {
        if (img != null) {
            gc.drawImage(
                img,
                col * GameConfig.CELL_SIZE,
                row * GameConfig.CELL_SIZE,
                GameConfig.CELL_SIZE,
                GameConfig.CELL_SIZE
            );
        }
    }

    private static void drawDestroyedBaseCrater(GraphicsContext gc, double cellX, double cellY) {
        gc.setFill(CRATER_OUTER);
        gc.fillOval(cellX + 4, cellY + 6, GameConfig.CELL_SIZE - 8, GameConfig.CELL_SIZE - 10);
        gc.setFill(CRATER_INNER);
        gc.fillOval(cellX + 10, cellY + 12, GameConfig.CELL_SIZE - 20, GameConfig.CELL_SIZE - 22);
    }

    public void renderEditorTile(Rectangle block, TileType tile) {
        block.setWidth(GameConfig.CELL_SIZE);
        block.setHeight(GameConfig.CELL_SIZE);
        block.setVisible(true);
        if (tile == TileType.EMPTY) {
            block.setFill(Color.web("#101010"));
        } else {
            block.setFill(textures.getTilePattern(tile));
        }
    }
}
