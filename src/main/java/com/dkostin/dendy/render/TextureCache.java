package com.dkostin.dendy.render;

import com.dkostin.dendy.model.Direction;
import com.dkostin.dendy.model.TileType;
import javafx.scene.image.Image;
import javafx.scene.paint.ImagePattern;

import java.util.EnumMap;
import java.util.Map;

/**
 * Singleton cache for all game textures.
 * Each image is loaded exactly once and converted to an ImagePattern for efficient reuse.
 */
public final class TextureCache {

    private static final TextureCache INSTANCE = new TextureCache();

    private final Map<TileType, ImagePattern> tilePatterns = new EnumMap<>(TileType.class);
    private final Map<Direction, ImagePattern> playerTankPatterns = new EnumMap<>(Direction.class);
    private final Map<Direction, ImagePattern> enemyTankPatterns = new EnumMap<>(Direction.class);

    private TextureCache() {
        // Load tile textures
        tilePatterns.put(TileType.GRASS, loadPattern("imgs/mapTextures/grass.png"));
        tilePatterns.put(TileType.ROAD, loadPattern("imgs/mapTextures/road.png"));
        tilePatterns.put(TileType.EMPTY, loadPattern("imgs/mapTextures/empty.png"));
        tilePatterns.put(TileType.METAL, loadPattern("imgs/mapTextures/metal.png"));
        tilePatterns.put(TileType.BLOCKS, loadPattern("imgs/mapTextures/blocks.png"));
        tilePatterns.put(TileType.WATER, loadPattern("imgs/mapTextures/water.png"));
        tilePatterns.put(TileType.BIRD, loadPattern("imgs/mapTextures/bird.png"));
        tilePatterns.put(TileType.SPAWN_FOR_ENEMIES, loadPattern("imgs/mapTextures/spawnNewEnemyTank.png"));

        // Load player tank direction textures
        playerTankPatterns.put(Direction.UP, loadPattern("imgs/tankPlayerUP.png"));
        playerTankPatterns.put(Direction.DOWN, loadPattern("imgs/tankPlayerDOWN.png"));
        playerTankPatterns.put(Direction.LEFT, loadPattern("imgs/tankPlayerLEFT.png"));
        playerTankPatterns.put(Direction.RIGHT, loadPattern("imgs/tankPlayerRIGHT.png"));

        // Load enemy tank direction textures
        enemyTankPatterns.put(Direction.UP, loadPattern("imgs/enemyTanks/grayEnemyUP.png"));
        enemyTankPatterns.put(Direction.DOWN, loadPattern("imgs/enemyTanks/grayEnemyDOWN.png"));
        enemyTankPatterns.put(Direction.LEFT, loadPattern("imgs/enemyTanks/grayEnemyLEFT.png"));
        enemyTankPatterns.put(Direction.RIGHT, loadPattern("imgs/enemyTanks/grayEnemyRIGHT.png"));
    }

    public static TextureCache getInstance() {
        return INSTANCE;
    }

    public ImagePattern getTilePattern(TileType type) {
        return tilePatterns.get(type);
    }

    public ImagePattern getPlayerTankPattern(Direction direction) {
        return playerTankPatterns.get(direction);
    }

    public ImagePattern getEnemyTankPattern(Direction direction) {
        return enemyTankPatterns.get(direction);
    }

    private static ImagePattern loadPattern(String path) {
        return new ImagePattern(new Image(path));
    }
}
