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
    void outOfBoundsReturnsMetal() {
        GameMap map = new GameMap();
        assertEquals(TileType.METAL, map.getTileAt(-1, 0));
        assertEquals(TileType.METAL, map.getTileAt(0, -1));
        assertEquals(TileType.METAL, map.getTileAt(15, 0));
        assertEquals(TileType.METAL, map.getTileAt(0, 15));
    }

    @Test
    void fromFlatListExtractsPlayerSpawnAsEmptyGroundNotGrass() {
        List<String> flat = buildFlatList();
        flat.set(214, "8"); // row 14, col 4

        GameMap map = GameMap.fromFlatList(flat);
        assertEquals(new GridPos(4, 14), map.getPlayerSpawnPos());
        assertEquals(4 * GameConfig.CELL_SIZE + 1, map.getPlayerSpawnX());
        assertEquals(14 * GameConfig.CELL_SIZE + 1, map.getPlayerSpawnY());
        assertEquals(TileType.EMPTY, map.getTileAt(4, 14), "Player spawn cell should be EMPTY ground");
    }

    @Test
    void fromFlatListExtractsEnemySpawnsAndBase() {
        List<String> flat = buildFlatList();
        flat.set(0, "7");
        flat.set(7, "7");
        flat.set(217, "6");

        GameMap map = GameMap.fromFlatList(flat);
        assertEquals(List.of(new GridPos(0, 0), new GridPos(7, 0)), map.getEnemySpawnPositions());
        assertEquals(new GridPos(7, 14), map.getBasePos());
        assertEquals(1, map.validatePlayable().size());
    }

    @Test
    void validatePlayableReportsMissingMarkers() {
        GameMap empty = new GameMap();
        assertEquals(3, empty.validatePlayable().size());

        empty.setTileAt(4, 14, TileType.TANK_PLAYER_UP);
        empty.setTileAt(7, 14, TileType.BIRD);
        empty.setTileAt(0, 0, TileType.SPAWN_FOR_ENEMIES);
        assertTrue(empty.validatePlayable().isEmpty());
    }

    @Test
    void fromFlatListRejectsMalformedInput() {
        assertThrows(IllegalArgumentException.class, () -> GameMap.fromFlatList(null));
        assertThrows(IllegalArgumentException.class, () -> GameMap.fromFlatList(List.of("2", "2")));
    }

    @Test
    void toFlatListRoundTripsIncludingMarkers() {
        List<String> original = buildFlatList();
        original.set(0, "7");
        original.set(10, "4");
        original.set(50, "3");
        original.set(214, "8");
        original.set(217, "6");

        GameMap map = GameMap.fromFlatList(original);
        List<String> result = map.toFlatList();

        assertEquals(original, result);
    }

    @Test
    void directionalDamageAccumulatesAcrossOrthogonalSides() {
        GameMap map = new GameMap();
        map.setTileAt(5, 5, TileType.BLOCKS);
        assertEquals(GameConfig.BRICK_MAX_HEALTH, map.getHealthAt(5, 5));

        // Hit from top (bullet traveling DOWN) -> erodes top by 8px
        map.damageAt(5, 5, Direction.DOWN);
        // Hit from left (bullet traveling RIGHT) -> erodes left by 8px without losing top erosion
        map.damageAt(5, 5, Direction.RIGHT);

        RectBounds bounds = map.getTileBounds(5, 5);
        assertEquals(5 * GameConfig.CELL_SIZE + GameConfig.BRICK_EROSION_PX, bounds.x());
        assertEquals(5 * GameConfig.CELL_SIZE + GameConfig.BRICK_EROSION_PX, bounds.y());
        assertEquals(GameConfig.CELL_SIZE - GameConfig.BRICK_EROSION_PX, bounds.width());
        assertEquals(GameConfig.CELL_SIZE - GameConfig.BRICK_EROSION_PX, bounds.height());
    }

    @Test
    void fullDamageDestroysBlock() {
        GameMap map = new GameMap();
        map.setTileAt(5, 5, TileType.BLOCKS);
        for (int i = 0; i < GameConfig.BRICK_MAX_HEALTH; i++) {
            map.damageAt(5, 5, Direction.DOWN);
        }
        assertEquals(0, map.getHealthAt(5, 5));
        assertEquals(TileType.EMPTY, map.getTileAt(5, 5));
        assertTrue(map.isPassableAt(5, 5));
    }

    @Test
    void offCenterDamageCarvesLShapeSubBricksWithoutTouchingOtherHalf() {
        GameMap map = new GameMap();
        map.setTileAt(5, 5, TileType.BLOCKS); // x = [200..240), y = [200..240)

        // Impact on left seam (x = 200) traveling UP -> blasts bottom sub-row (sr=3), left 2 sub-cols (sc=0,1)
        map.damageAt(5, 5, Direction.UP, 200.0, 239.0);

        assertFalse(map.hasSubBrick(5, 5, 0, 3), "Bottom-left sub-brick (0,3) should be chipped away");
        assertFalse(map.hasSubBrick(5, 5, 1, 3), "Bottom-left sub-brick (1,3) should be chipped away");
        assertTrue(map.hasSubBrick(5, 5, 2, 3), "Bottom-right sub-brick (2,3) should remain intact");
        assertTrue(map.hasSubBrick(5, 5, 3, 3), "Bottom-right sub-brick (3,3) should remain intact");
        assertTrue(map.hasSubBrick(5, 5, 0, 2), "Row above (0,2) should remain intact");
    }

    @Test
    void supportsSmallMediumAndLargePresetMapSizesAndPlayer2Spawn() {
        for (MapSize size : MapSize.values()) {
            List<String> flat = new ArrayList<>(size.totalCells());
            for (int i = 0; i < size.totalCells(); i++) {
                flat.add(String.valueOf(TileType.EMPTY.getId()));
            }
            int g = size.getGridSize();
            flat.set(0, String.valueOf(TileType.SPAWN_FOR_ENEMIES.getId()));
            flat.set((g - 1) * g + 2, String.valueOf(TileType.TANK_PLAYER_UP.getId()));
            flat.set((g - 1) * g + (g / 2), String.valueOf(TileType.BIRD.getId()));

            GameMap map = GameMap.fromFlatList(flat);
            assertEquals(size, map.getMapSize());
            assertEquals(g, map.getGridSize());
            assertEquals(g * GameConfig.CELL_SIZE, map.getPixelSize());
            assertTrue(map.validatePlayable().isEmpty());

            // Automatic P2 spawn fallback is distinct from P1 and Base
            GridPos autoP2 = map.resolvePlayer2SpawnPos();
            assertTrue(autoP2.isInBounds(g));
            assertNotEquals(map.getPlayerSpawnPos(), autoP2);
            assertNotEquals(map.getBasePos(), autoP2);
            assertEquals(flat, map.toFlatList());
        }
    }

    @Test
    void fortifyBaseRingReinforcesSurroundingCellsWithSteelAndRestoresBricks() {
        GameMap map = new GameMap(MapSize.SMALL);
        map.setTileAt(6, 12, TileType.BIRD);

        List<GridPos> fortified = map.fortifyBaseRing(TileType.METAL);
        assertFalse(fortified.isEmpty());
        assertEquals(TileType.METAL, map.getTileAt(5, 12));
        assertEquals(TileType.METAL, map.getTileAt(6, 11));
        assertEquals(TileType.METAL, map.getTileAt(7, 12));
        assertEquals(TileType.BIRD, map.getTileAt(6, 12));

        map.fortifyBaseRing(TileType.BLOCKS);
        assertEquals(TileType.BLOCKS, map.getTileAt(5, 12));
        assertEquals(GameConfig.BRICK_MAX_HEALTH, map.getHealthAt(5, 12));
    }

    @Test
    void destroyBaseAtClearsTileAndMarksDestroyed() {
        GameMap map = new GameMap();
        map.setTileAt(7, 14, TileType.BIRD);
        assertFalse(map.isBaseDestroyed());

        map.destroyBaseAt(7, 14);
        assertTrue(map.isBaseDestroyed());
        assertEquals(TileType.EMPTY, map.getTileAt(7, 14));
    }

    private static List<String> buildFlatList() {
        List<String> flat = new ArrayList<>(GameConfig.TOTAL_CELLS);
        for (int i = 0; i < GameConfig.TOTAL_CELLS; i++) {
            flat.add(String.valueOf(TileType.EMPTY.getId()));
        }
        return flat;
    }
}
