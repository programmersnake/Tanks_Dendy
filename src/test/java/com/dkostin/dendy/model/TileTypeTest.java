package com.dkostin.dendy.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.*;

class TileTypeTest {

    @Test
    void fromIdReturnsCorrectType() {
        assertEquals(TileType.GRASS, TileType.fromId(0));
        assertEquals(TileType.ROAD, TileType.fromId(1));
        assertEquals(TileType.EMPTY, TileType.fromId(2));
        assertEquals(TileType.METAL, TileType.fromId(3));
        assertEquals(TileType.BLOCKS, TileType.fromId(4));
        assertEquals(TileType.WATER, TileType.fromId(5));
        assertEquals(TileType.BIRD, TileType.fromId(6));
        assertEquals(TileType.SPAWN_FOR_ENEMIES, TileType.fromId(7));
        assertEquals(TileType.TANK_PLAYER_UP, TileType.fromId(8));
    }

    @Test
    void fromIdThrowsOnUnknownId() {
        assertThrows(IllegalArgumentException.class, () -> TileType.fromId(99));
    }

    @Test
    void fromStringIdHandlesTrimmingAndRejectsInvalidInput() {
        assertEquals(TileType.METAL, TileType.fromStringId(" 3 "));
        assertThrows(IllegalArgumentException.class, () -> TileType.fromStringId(""));
        assertThrows(IllegalArgumentException.class, () -> TileType.fromStringId(null));
        assertThrows(IllegalArgumentException.class, () -> TileType.fromStringId("abc"));
    }

    @Test
    void tileFlagsMatchGameplayRules() {
        assertTrue(TileType.GRASS.isPassable());
        assertTrue(TileType.GRASS.isRenderOnTop());
        assertFalse(TileType.GRASS.isDestructible());

        assertFalse(TileType.METAL.isPassable());
        assertFalse(TileType.METAL.isDestructible());
        assertFalse(TileType.METAL.isBulletPassable());

        assertFalse(TileType.BLOCKS.isPassable());
        assertTrue(TileType.BLOCKS.isDestructible());
        assertFalse(TileType.BLOCKS.isBulletPassable());

        assertFalse(TileType.WATER.isPassable());
        assertTrue(TileType.WATER.isBulletPassable());

        assertFalse(TileType.BIRD.isPassable());
        assertTrue(TileType.BIRD.isDestructible());
    }

    @ParameterizedTest
    @EnumSource(TileType.class)
    void everyTileTypeHasUniqueId(TileType type) {
        assertEquals(type, TileType.fromId(type.getId()));
    }

    @Test
    void palettesContainExpectedTiles() {
        assertEquals(6, TileType.EDITOR_TILE_COUNT);
        assertEquals(12, TileType.EDITOR_PALETTE.size());
        assertEquals(TileType.TANK_PLAYER2_UP, TileType.fromId(9));
        assertTrue(TileType.ICE.isPassable());
        assertTrue(TileType.BRIDGE.isPassable());
        assertTrue(TileType.BRIDGE.isDestructible());
    }
}
