package com.dkostin.dendy.model;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GameMapTest {

    @Test
    void emptyMapIsAllEmpty() {
        GameMap map = new GameMap();
        for (int row = 0; row < GameConfig.GRID_SIZE; row++) {
            for (int col = 0; col < GameConfig.GRID_SIZE; col++) {
                assertEquals(TileType.EMPTY, map.getTileAt(col, row));
            }
        }
    }

    @Test
    void setAndGetTile() {
        GameMap map = new GameMap();
        map.setTileAt(5, 3, TileType.METAL);
        assertEquals(TileType.METAL, map.getTileAt(5, 3));
    }

    @Test
    void outOfBoundsReturnsMetal() {
        GameMap map = new GameMap();
        assertEquals(TileType.METAL, map.getTileAt(-1, 0));
        assertEquals(TileType.METAL, map.getTileAt(0, -1));
        assertEquals(TileType.METAL, map.getTileAt(15, 0));
        assertEquals(TileType.METAL, map.getTileAt(0, 15));
    }

    @Test
    void getTileAtPixelWorks() {
        GameMap map = new GameMap();
        map.setTileAt(2, 3, TileType.WATER);
        assertEquals(TileType.WATER, map.getTileAtPixel(85, 125));
    }

    @Test
    void fromFlatListExtractsPlayerSpawn() {
        List<String> flat = buildFlatList();
        flat.set(214, "8");

        GameMap map = GameMap.fromFlatList(flat);
        assertEquals(4 * GameConfig.CELL_SIZE, map.getPlayerSpawnX());
        assertEquals(14 * GameConfig.CELL_SIZE, map.getPlayerSpawnY());
        assertEquals(TileType.GRASS, map.getTileAt(4, 14));
    }

    @Test
    void fromFlatListExtractsEnemySpawns() {
        List<String> flat = buildFlatList();
        flat.set(0, "7");
        flat.set(7, "7");

        GameMap map = GameMap.fromFlatList(flat);
        assertEquals(2, map.getEnemySpawnPositions().size());
    }

    @Test
    void toFlatListRoundTrips() {
        List<String> original = buildFlatList();
        original.set(10, "4");
        original.set(50, "3");
        original.set(100, "5");

        GameMap map = GameMap.fromFlatList(original);
        List<String> result = map.toFlatList();

        assertEquals(original.size(), result.size());
        assertEquals("4", result.get(10));
        assertEquals("3", result.get(50));
        assertEquals("5", result.get(100));
    }

    // --- Health system tests ---

    @Test
    void blocksStartWithMaxHealth() {
        GameMap map = new GameMap();
        map.setTileAt(5, 5, TileType.BLOCKS);
        assertEquals(GameConfig.BRICK_MAX_HEALTH, map.getHealthAt(5, 5));
    }

    @Test
    void damageDecrementsHealth() {
        GameMap map = new GameMap();
        map.setTileAt(5, 5, TileType.BLOCKS);
        int remaining = map.damageAt(5, 5);
        assertEquals(GameConfig.BRICK_MAX_HEALTH - 1, remaining);
        assertEquals(TileType.BLOCKS, map.getTileAt(5, 5), "Should still be BLOCKS");
    }

    @Test
    void fullDamageDestroysBlock() {
        GameMap map = new GameMap();
        map.setTileAt(5, 5, TileType.BLOCKS);
        for (int i = 0; i < GameConfig.BRICK_MAX_HEALTH; i++) {
            map.damageAt(5, 5);
        }
        assertEquals(0, map.getHealthAt(5, 5));
        assertEquals(TileType.EMPTY, map.getTileAt(5, 5), "Should be EMPTY after full damage");
        assertTrue(map.isPassableAt(5, 5), "Destroyed block should be passable");
    }

    @Test
    void isPassableAtWorksForDestroyedBlocks() {
        GameMap map = new GameMap();
        map.setTileAt(3, 3, TileType.BLOCKS);
        assertFalse(map.isPassableAt(3, 3), "Blocks should not be passable");

        // Destroy it
        for (int i = 0; i < GameConfig.BRICK_MAX_HEALTH; i++) {
            map.damageAt(3, 3);
        }
        assertTrue(map.isPassableAt(3, 3), "Destroyed blocks should be passable");
    }

    @Test
    void fromFlatListInitializesBlockHealth() {
        List<String> flat = buildFlatList();
        flat.set(33, "4"); // row 2, col 3
        GameMap map = GameMap.fromFlatList(flat);
        assertEquals(GameConfig.BRICK_MAX_HEALTH, map.getHealthAt(3, 2));
    }

    @Test
    void nonBlockTilesHaveZeroHealth() {
        GameMap map = new GameMap();
        map.setTileAt(5, 5, TileType.METAL);
        assertEquals(0, map.getHealthAt(5, 5));
    }

    private List<String> buildFlatList() {
        List<String> flat = new ArrayList<>();
        for (int i = 0; i < GameConfig.GRID_SIZE * GameConfig.GRID_SIZE; i++) {
            flat.add(String.valueOf(TileType.EMPTY.getId()));
        }
        return flat;
    }
}
